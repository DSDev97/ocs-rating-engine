# OCS Voice CCR Event Flow — Complete End-to-End Reference

> **Scope:** This document explains the full lifecycle of a voice call inside the OCS microservice — from the moment a Diameter CCR-Initial arrives over gRPC, through Updates and re-authorizations, to the final CCR-Terminate with rating, settlement, and rated-record publishing.

---

## Table of Contents

1. [Architecture Overview](#1-architecture-overview)
2. [Zone Lookup Mechanism (In-Depth)](#2-zone-lookup-mechanism-in-depth)
3. [CCR-Initial Event](#3-ccr-initial-event)
   - 3.1 [Subscriber Validation](#31-subscriber-validation)
   - 3.2 [Plan Resolution](#32-plan-resolution)
   - 3.3 [Balance Synchronization](#33-balance-synchronization)
   - 3.4 [Rate Package Resolution via Zone Lookup](#34-rate-package-resolution-via-zone-lookup)
   - 3.5 [Granted-Units Calculation](#35-granted-units-calculation)
   - 3.6 [Reservation Creation](#36-reservation-creation)
   - 3.7 [Session Creation](#37-session-creation)
   - 3.8 [CCA-Initial Response](#38-cca-initial-response)
4. [CCR-Update Event](#4-ccr-update-event)
   - 4.1 [Usage Accounting](#41-usage-accounting)
   - 4.2 [Re-Authorization Decision](#42-re-authorization-decision)
   - 4.3 [Non-Monetary Exhaustion & Bifurcation](#43-non-monetary-exhaustion--bifurcation)
   - 4.4 [Monetary Exhaustion (Forced Termination)](#44-monetary-exhaustion-forced-termination)
   - 4.5 [Reauthorization Grant & Reservation Update](#45-reauthorization-grant--reservation-update)
   - 4.6 [CCA-Update Response](#46-cca-update-response)
5. [CCR-Terminate Event](#5-ccr-terminate-event)
   - 5.1 [Bifurcated Call Split](#51-bifurcated-call-split)
   - 5.2 [Rating Calculation](#52-rating-calculation)
   - 5.3 [Reservation Settlement](#53-reservation-settlement)
   - 5.4 [Balance Settlement](#54-balance-settlement)
   - 5.5 [Wallet Deduction & Kafka Publish](#55-wallet-deduction--kafka-publish)
   - 5.6 [Session Termination](#56-session-termination)
   - 5.7 [Rated Record Creation & Kafka Publish](#57-rated-record-creation--kafka-publish)
   - 5.8 [CCA-Terminate Response](#58-cca-terminate-response)
6. [Data Model Reference](#6-data-model-reference)
7. [Flow Diagram](#7-flow-diagram)

---

## 1. Architecture Overview

```
Diameter Peer (Gy/Ro)
        │  gRPC (Protobuf)
        ▼
┌──────────────────────────────────────────────────────────┐
│           OCSDiameterGatewayService (gRPC)               │
│  processCCRInitial / processCCRUpdate / processCCRTerminate │
└──────────┬───────────────────┬──────────────────┬────────┘
           │                   │                  │
     ┌─────▼─────┐     ┌──────▼──────┐    ┌──────▼──────┐
     │ CCRInitial │     │ CCRUpdate   │    │ CCRTerminate│
     │  Handler   │     │  Handler    │    │   Handler   │
     └─────┬──────┘     └──────┬──────┘    └──────┬──────┘
           │                   │                  │
     ┌─────▼───────────────────▼──────────────────▼──────┐
     │            Service Layer (Spring @Service)          │
     │  PlanResolutionService · BalanceService ·           │
     │  VoiceRatingEngineService · ReservationService ·    │
     │  BalanceSettlementService · SessionManager          │
     └─────┬───────────────────┬──────────────────┬──────┘
           │                   │                  │
     ┌─────▼──────┐   ┌───────▼──────┐   ┌──────▼──────┐
     │  ZoneLookup │   │   Redis      │   │  PostgreSQL │
     │  (Trie L1/L2)│  │  (Session)   │   │  (Balance)  │
     └─────────────┘   └──────────────┘   └─────────────┘
```

**Key design decisions:**
- All handlers execute inside a **`PartitionedExecutorService`** keyed on `customerId` → eliminates per-subscriber race conditions.
- Sessions are persisted to **PostgreSQL** with optimistic locking (`@Version`) and cached in **Redis** (1 h TTL).
- Zone lookups use a **3-tier Trie cache** (L1 in-memory → L2 Redis → L3 DB).
- Balance operations use a **retry utility** with exponential backoff for optimistic-lock conflicts.

---

## 2. Zone Lookup Mechanism (In-Depth)

Zone lookup is one of the most performance-critical paths — it is invoked on **every CCR-Initial**, **every plan resolution**, and **every re-authorization**. The system uses a multi-level Trie-based cache to bring lookup time down from ~50 ms (DB) to **~10–50 µs (L1 Trie)**.

### 2.1 Data Model

| Entity | Table | Key Fields |
|---|---|---|
| `Zone` | `tblt_zone` | `zoneId`, `zoneName`, `prefixPattern`, `minLength`, `maxLength`, `description` |
| `RatePackageGroupMapping` | `tblt_rate_package_group_mapping` | `groupId`, `ratePackageId`, `zoneMappingId`, `packageType` (MONETARY / NON_MONETARY), `pulseValue`, `pulseUnit`, `roundingMode` |
| `RatePackage` | (separate table) | `id`, `packageName`, `ratePerPulse`, `roundingMode`, `pulse` (FK → `PulseManagement`) |

**`Zone.prefixPattern`** is a comma-separated list of phone-number prefixes (e.g. `"91,9198,9199"`). Each prefix becomes a path in the Trie.

### 2.2 Trie Data Structure (`ZonePrefixTrie`)

```
Root
 ├── '9'
 │   ├── '1'          ← isEndOfPrefix = true, zoneName = "National"
 │   │   ├── '9'
 │   │   │   └── '8'  ← isEndOfPrefix = true, zoneName = "Metro"   (longer = higher priority)
 │   │   └── '7'
 │   │       └── '6'  ← isEndOfPrefix = true, zoneName = "B-Circle"
```

Each `TrieNode` stores:
- `zoneName` — the zone this prefix maps to
- `priority` — equal to the depth of the node (longer prefix = higher priority = wins)
- `minLength` / `maxLength` — valid total phone-number lengths for this zone

### 2.3 Search Algorithm (Longest-Prefix-Match with Length Validation)

```java
public String search(String phoneNumber) {
    TrieNode current = root;
    String lastMatchedZone = null;
    int lastMatchedPriority = -1;

    for (int i = 0; i < phoneNumber.length(); i++) {
        char digit = phoneNumber.charAt(i);
        if (!current.children.containsKey(digit)) break;
        current = current.children.get(digit);

        if (current.isEndOfPrefix) {
            if (current.isValidLength(phoneNumber.length())) {
                if (current.priority > lastMatchedPriority) {
                    lastMatchedZone = current.zoneName;
                    lastMatchedPriority = current.priority;
                }
            }
        }
    }
    return lastMatchedZone;
}
```

**Walkthrough for `"91987654321"` (length = 11):**

| Step | Digit | Node | isEndOfPrefix? | Valid Length? | Action |
|------|-------|------|---------------|--------------|--------|
| 1 | `9` | root→9 | false | — | continue |
| 2 | `1` | root→9→1 | **true** ("National") | 11 ∈ [10,12] ✓ | `lastMatchedZone = "National"`, priority = 2 |
| 3 | `9` | root→9→1→9 | false | — | continue |
| 4 | `8` | root→9→1→9→8 | **true** ("Metro") | 11 ∈ [10,12] ✓ | `lastMatchedZone = "Metro"`, priority = 4 ← **wins** |
| 5 | `7` | no child | — | — | **break** |

**Result:** `"Metro"` (longest valid prefix match)

### 2.4 Three-Level Cache Strategy

```
Request ──► L1: In-Memory Trie (ConcurrentHashMap<groupId, ZonePrefixTrie>)
            │  HIT → return zone in ~10–50 µs
            │  MISS
            ▼
           L2: Redis (serialized Trie, key = "zone:trie:{groupId}", TTL = 1 h)
            │  HIT → promote to L1, return zone in ~2–5 ms
            │  MISS
            ▼
           L3: PostgreSQL (load RatePackageGroupMapping → Zone → rebuild Trie)
               ~50 ms, then cache in L1+L2
```

**Cache warm-up** happens at application startup via `@PostConstruct` on `ZoneLookupService` — it iterates every `RatePackageGroupMapping`, loads the associated `Zone`, and calls `trieCacheService.initializeTrie(groupId, zone)` for zero cold-start latency.

**Cache invalidation** is triggered by admin REST API updates → `invalidateZoneCache(groupId)` → removes from L1 + deletes Redis key → immediately rebuilds from DB.

### 2.5 Integration with Plan Resolution

```
PlanResolutionService.resolveRatePackage(packageGroupId, calledNumber)
        │
        ▼
ZoneLookupService.getZoneForNumber(packageGroupId, calledNumber)
        │  returns zoneName (e.g. "Metro")
        ▼
zoneRepository.findByZoneName(zoneName) → zoneEntity (with zoneId)
        │
        ▼
ratePackageGroupMappingRepo.findAllByGroupIdAndZoneMappingId(groupId, zoneId)
        │  returns List<RatePackageGroupMapping>
        ▼
Filter by PackageType:
  ├── MONETARY mapping  → required (must exist)
  └── NON_MONETARY mapping → optional
```

---

## 3. CCR-Initial Event

**Trigger:** Diameter peer sends `CCR-Initial` via gRPC `ProcessCCRInitial`.

**Entry point:** `OCSDiameterGatewayService.processCCRInitial()` → `CCRInitialRequestHandler.handle()`

### 3.1 Subscriber Validation

```
CustomerValidationService.resolveCustomerId(subscriberId)
  → looks up Customers table by subscriber ID
  → returns internal customerId or null
  → null → return SUBSCRIBER_NOT_FOUND immediately
```

The request is then dispatched to `PartitionedExecutorService.submitAndWait(customerId, ...)` — this ensures all operations for a single subscriber are serialized, preventing double-reservation races.

### 3.2 Plan Resolution

**Service:** `PlanResolutionService.resolvePlan(customerId, request, ServiceType.VOICE)`

**Algorithm:**

```
1. custPlanMappingRepository.findByCustid(customerId)
   → List<CustPlanMapping>  (a subscriber can have multiple plans)

2. Sort by priority DESCENDING (100 = highest → 99 → 98...)

3. FOR EACH mapping in priority order:
     a. Load PostpaidPlan from DB
     b. Check isVoicePlanEnabled():
          - voiceFlag        == true
          - voiceLimit       > 0       (quota in seconds/minutes/hours)
          - voiceType        != null   (unit: SECOND/MINUTE/HOUR)
          - voiceRatePackageGroup > 0  (rate package group ID)
     c. FIRST plan that passes → resolve rate package (see §3.4)
     d. Return PlanResolutionResult

4. No voice plan found → throw IllegalArgumentException
```

**`PlanResolutionResult` contains:**

| Field | Purpose |
|---|---|
| `plan` | The resolved `PostpaidPlan` |
| `packageGroupId` | `plan.getVoiceRatePackageGroup()` |
| `custPlanMapping` | Priority metadata |
| `monetaryRatePackageGroupMapping` | MONETARY rate package mapping |
| `nonMonetaryRatePackageGroupMapping` | NON_MONETARY rate package mapping (may be null) |
| `ratePackage` | Resolved MONETARY `RatePackage` |
| `zone` | Resolved zone name |

### 3.3 Balance Synchronization

**Service:** `BalanceService.syncBalanceFromPlan(customerId, msisdn, planResult)`

This ensures the **Balance** row is in sync with the plan's quota and the customer's wallet:

```
NON_MONETARY available = plan.voiceLimit (converted to seconds)
                         − nonMonetaryConsumed − nonMonetaryReserved

MONETARY available     = customer.walletBalance
                         − monetaryConsumed − smsMonetaryConsumed − monetaryReserved

Active balance type    = NON_MONETARY (if nonMonetaryAvailable > 0)
                         else MONETARY
```

After sync, `getBalance()` returns a `BalanceDTO` with `availableBalance`, `balanceType`, and `version`.

### 3.4 Rate Package Resolution via Zone Lookup

This is the bridge between plan resolution and rating. See **Section 2.5** for full detail.

**Quick summary for CCR-Initial:**
```
calledNumber + plan.voiceRatePackageGroup
        │
        ▼ ZoneLookupService (Trie)
    zoneName (e.g. "Metro")
        │
        ▼ DB lookup
    RatePackageGroupMapping (MONETARY + NON_MONETARY)
        │
        ▼
    RatePackage (contains pulse config, ratePerPulse)
```

### 3.5 Granted-Units Calculation

**Service:** `RegistryUtils.calculateVoiceSliceGrantedUnits()`

| Balance Type | Formula |
|---|---|
| **NON_MONETARY** | `voiceSlice = availableBalance × 10%` → `grantedUnits = min(voiceSlice, MAX_GRANTED_UNITS=3600s)` |
| **MONETARY** | Convert monetary amount to seconds: `seconds = (balance / ratePerMinute) × 60` → `grantedUnits = min(MIN_GRANTED_UNITS=600s, seconds)` |

Clamped to `[MIN_GRANTED_UNITS(600s=10min), MAX_GRANTED_UNITS(3600s=60min)]`.

### 3.6 Reservation Creation

**Reserve amount calculation** differs by type:

| Type | Calculation |
|---|---|
| **NON_MONETARY (pulse-based)** | `seconds → convertToPulseUnit → ceil/floor pulses → pulses × pulseValue → convertBackToSeconds` |
| **NON_MONETARY (flat)** | `reserveAmount = grantedUnits` (raw seconds) |
| **MONETARY** | `reserveAmount = (grantedUnits / 60) × ratePerMinute` |

**NON_MONETARY pulse-based reservation example:**
```
grantedUnits = 600s, pulseValue = 10, pulseUnit = "SECOND", roundingMode = "UPPER"
→ 600s = 600 seconds in pulse unit
→ pulses = ceil(600 / 10) = 60
→ reserved = 60 × 10 = 600 seconds
→ Reserve 600 units from non-monetary balance
```

**Balance reservation** moves funds from `available` → `reserved`:
```
MONETARY:    monetaryAvailable  -= reserveAmount
             monetaryReserved   += reserveAmount
NON_MONETARY: nonMonetaryAvailable -= reserveAmount
              nonMonetaryReserved  += reserveAmount
```

A `Reservation` record is created in the DB (`ReservationService.createReservation()`).

### 3.7 Session Creation

**Service:** `SessionManager.createSessionWithContext()`

A `CallSession` entity is persisted with the full context:

```
CallSession {
  sessionId, customerId, msisdn, calledNumber, zone,
  serviceType: VOICE,
  sessionState: ACTIVE, status: ACTIVE,
  ratePackageId, packageGroupId,
  ratePerMinute,
  balanceTypeUsed: MONETARY | NON_MONETARY,
  grantedUnits: 600,
  consumedUnits: 0,
  remainingUnits: 600,
  reservedAmount,
  planId, planName,
  nonMonetaryPulseValue, nonMonetaryPulseUnit, nonMonetaryRoundingMode,
  reauthCount: 0,
  startTime: now()
}
```

Saved to PostgreSQL + cached in Redis (`session:{sessionId}`, TTL 1 h).

### 3.8 CCA-Initial Response

```protobuf
CCAInitialResponse {
  result_code:       SUCCESS
  session_id:        "<diameter-session-id>"
  granted_units:     600          // seconds
  validity_time:     3600         // 1 hour
  balance_type_used: NON_MONETARY // or MONETARY
  remaining_balance: 5400.0       // after reservation
  message:           "Success"
}
```

---

## 4. CCR-Update Event

**Trigger:** Diameter peer sends `CCR-Update` when the granted units are nearing exhaustion.

**Entry point:** `OCSDiameterGatewayService.processCCRUpdate()` → `CCRUpdateRequestHandler.handle()`

### 4.1 Usage Accounting

```
session = sessionManager.refreshSession(sessionId)    // DB + Redis refresh

newConsumedUnits  = session.consumedUnits + request.usedUnits
newRemainingUnits = session.remainingUnits − request.usedUnits
remainingPct      = newRemainingUnits / session.grantedUnits
```

For bifurcated calls (already on monetary), monetary consumption is tracked separately:
```
if (isBifurcatedCall && balanceTypeUsed == MONETARY):
    sessionManager.updateMonetaryConsumption(sessionId, request.usedUnits)
```

### 4.2 Re-Authorization Decision

**Threshold:** `RatingConstants.REAUTH_THRESHOLD = 0.20` (20%)

```
if (remainingPct >= 0.20):
    // No reauth needed
    return CCA-Update SUCCESS with current grantedUnits
else:
    // Trigger re-authorization
    → calculate new voice slice
    → reserve additional balance
    → update session
```

### 4.3 Non-Monetary Exhaustion & Bifurcation

This is the most complex path — when the NON_MONETARY quota runs out mid-call:

```
if (balance.availableBalance < additionalGrantedUnits):

  if (balanceType == NON_MONETARY):
    ┌─ Step 1: Settle non-monetary balance ───────────────────────────────┐
    │  balanceService.settleOnNonMonetaryBalance(customerId, planId,      │
    │      consumedUnits, session)                                        │
    │  → nonMonetaryReserved = 0                                          │
    │  → nonMonetaryConsumed += usedUnits (with pulse rounding)           │
    │  → nonMonetaryAvailable += unused (refunded)                        │
    └─────────────────────────────────────────────────────────────────────┘
                              │
                              ▼
    ┌─ Step 2: Check monetary availability ──────────────────────────────┐
    │  Balance updated = balanceRepository.findByCustomerIdAndPlanId()   │
    │  if (monetaryAvailable > 0):                                       │
    │      balance = balanceService.atomicUpdateForBalanceAndSession()   │
    │      → Clears all reserved (both types)                            │
    │      → Sets activeBalanceType = MONETARY                           │
    │                                                                     │
    │      Recalculate granted units for monetary:                        │
    │        additionalGrantedUnits = calculateVoiceSliceGrantedUnits(    │
    │            monetaryAvailable, MONETARY, ratePerMinute, ...)         │
    │                                                                     │
    │      Record conversion point:                                       │
    │        sessionManager.recordConversion(session,                     │
    │            nonMonetaryConsumedUnits=consumedUnits,                  │
    │            ratePerMinute, additionalGrantedUnits)                   │
    │        → isBifurcatedCall = true                                    │
    │        → balanceTypeUsed = MONETARY                                 │
    │        → conversionTimestamp = now()                                │
    │        → monetaryConsumedUnits = 0 (fresh counter)                  │
    │                                                                     │
    │  else (monetary also exhausted):                                    │
    │      → Settle reservation                                           │
    │      → Terminate session                                            │
    │      → Create rated record (zero charge for non-monetary)           │
    │      → Return CALL_SETTLED                                          │
    └─────────────────────────────────────────────────────────────────────┘
```

**Bifurcated call** = a single voice call where the first portion consumed NON_MONETARY quota and the remaining portion consumed MONETARY wallet balance. The conversion timestamp is recorded so that rating at termination can correctly split the two portions.

### 4.4 Monetary Exhaustion (Forced Termination)

```
if (balanceType == MONETARY && balance < additionalGrantedUnits):
    return CCAUpdateResponse {
        result_code: INSUFFICIENT_BALANCE
        granted_units: 0
        validity_time: 0
        message: "Insufficient balance - terminate call"
    }
    // Diameter peer will send CCR-Terminate
```

### 4.5 Reauthorization Grant & Reservation Update

When balance is sufficient:

```
1. Calculate voice slice (same formula as Initial)
2. Calculate reserve amount (pulse-based for NON_MONETARY, rate-based for MONETARY)
3. balanceService.reserveBalance(customerId, planId, reserveAmount, type)
4. reservationService.addReservation(session, reserveAmount, grantedUnits, type)
5. sessionManager.updateGrantedAndRemaining(session, grantedUnits, reserveAmount, ratePerMinute)
   → grantedUnits = additionalGrant
   → remainingUnits = additionalGrant
   → reauthCount += 1
   → reservedAmount += reserveAmount (MONETARY) OR reservedUnits += reserveAmount (NON_MONETARY)
```

### 4.6 CCA-Update Response

```protobuf
CCAUpdateResponse {
  result_code:       SUCCESS | INSUFFICIENT_BALANCE | CALL_SETTLED
  session_id:        "<session-id>"
  granted_units:     600          // additional seconds granted
  validity_time:     3600
  balance_type_used: MONETARY     // may change after bifurcation
  remaining_balance: 45.50
  message:           "Success"
}
```

---

## 5. CCR-Terminate Event

**Trigger:** Diameter peer sends `CCR-Terminate` when the call ends (normal or forced).

**Entry point:** `OCSDiameterGatewayService.processCCRTerminate()` → `CCRTerminateRequestHandler.handle()`

### 5.1 Bifurcated Call Split

```
totalUsedUnits = request.totalUsedUnits

if (session.isBifurcatedCall && session.nonMonetaryConsumedUnits > 0):
    nonMonetaryUnits = session.nonMonetaryConsumedUnits
    monetaryUnits    = totalUsedUnits − nonMonetaryUnits
else:
    monetaryUnits    = totalUsedUnits  (if balanceTypeUsed == MONETARY)
    nonMonetaryUnits = 0
```

### 5.2 Rating Calculation

**Only the MONETARY portion is rated.** Non-monetary usage was already accounted for via quota deduction.

**Service:** `VoiceRatingEngineService.calculateRate(ratePackageId, packageGroupId, calledNumber, monetarySeconds)`

```
1. Load RatePackage (from cache or DB)
2. If not cached → zone lookup → find RatePackageGroupMapping → load RatePackage
3. Get PulseManagement config (pulseValue, pulseUnit)
4. Convert duration to pulse unit:
     durationInPulseUnit = UnitConverter.convertSecondsToTimeUnit(monetarySeconds, pulseUnit)
5. Calculate pulses consumed:
     pulsesConsumed = calculateTimePulses(durationInPulseUnit, pulseValue, roundingMode)
6. totalCharge = pulsesConsumed × ratePerPulse
7. ratePerMinute = calculateRatePerMinute(ratePackage)
8. Return RatingContext { totalCharge, ratePerMinute, zoneName, ratedUnits, ... }
```

**Rating example:**
```
monetarySeconds = 420, pulseValue = 10, pulseUnit = "SECOND", ratePerPulse = 0.50, roundingMode = "UPPER"
→ durationInPulseUnit = 420 seconds
→ pulsesConsumed = ceil(420 / 10) = 42 pulses
→ totalCharge = 42 × 0.50 = 21.00
```

### 5.3 Reservation Settlement

**Service:** `ReservationService.settleReservation()`

| Balance Type | Settlement |
|---|---|
| **MONETARY** | `refundAmount = reservedAmount − totalCharge`; `consumedAmount = totalCharge` |
| **NON_MONETARY** | `refundUnits = grantedUnits − consumedUnits` |

Reservation status → `SETTLED`.

### 5.4 Balance Settlement

**Service:** `BalanceSettlementService.settleBalance()`

Three paths depending on call type:

| Scenario | Logic |
|---|---|
| **Bifurcated** | Monetary: consume from `monetaryReserved` first, then `monetaryAvailable`; add to `monetaryConsumed`. Non-monetary portion was already settled in the Update handler. |
| **Pure MONETARY** | Same as bifurcated monetary portion. Charge is capped at `monetaryReserved + monetaryAvailable`. |
| **Pure NON_MONETARY** | Apply pulse rounding to used units; consume from `nonMonetaryReserved`; refund unused to `nonMonetaryAvailable`; add to `nonMonetaryConsumed`. |

**NON_MONETARY pulse rounding at settlement:**
```
usedUnits = 420s, pulseValue = 10, pulseUnit = "SECOND", roundingMode = "UPPER"
→ pulses = ceil(420 / 10) = 42
→ actualDeduction = 42 × 10 = 420s
→ unusedUnits = nonMonetaryReserved − 420
→ nonMonetaryConsumed += 420
→ nonMonetaryAvailable += unusedUnits (refund)
```

### 5.5 Wallet Deduction & Kafka Publish

**Service:** `CustomerWalletService.deductWalletBalance(customerId, totalCharge, session)`

- Deducts `totalCharge` from the customer's wallet balance in the `Customers` table
- Publishes a wallet-update event to Kafka for downstream consumers (billing, notifications)
- Failure is logged but does **not** fail the termination (graceful degradation)

### 5.6 Session Termination

**Service:** `SessionManager.terminateSession()`

```
session.sessionState   = TERMINATED
session.status         = TERMINATED
session.consumedUnits  = totalUsedUnits
session.consumedAmount = totalCharge       (MONETARY only)
session.totalCharge    = totalCharge       (MONETARY only)
session.pulseCount     = ratingContext.ratedUnits
session.endTime        = now()
```

Session is saved to DB and **removed from Redis cache**.

### 5.7 Rated Record Creation & Kafka Publish

**Service:** `VoiceRatingEngineService.createVoiceRatedRecord()`

The `RatedRecord` is the final, auditable record of the call:

```
RatedRecord {
  sessionId, customerId, username (msisdn),
  sessionStartTime, sessionEndTime,
  sessionDurationSeconds = totalUsedSeconds,
  serviceType = "VOICE",
  ratingStatus = "RATED",
  ratingDate = now(),

  // Bifurcation split
  nonMonetaryUsedSeconds = nonMonetarySeconds (or totalUsedSeconds if pure non-monetary)
  monetaryUsedSeconds    = monetarySeconds   (0 if pure non-monetary)
  isBifurcatedCall       = true/false
  conversionTimestamp    = when bifurcation happened (or null)

  // Rate package metadata (frozen at time of rating)
  ratePackageGroupId, ratePackageGroupName,
  ratePackageId, ratePackageName,
  rateUnit (pulse unit), roundingMode,

  // Charges (MONETARY only)
  totalCharge, overageCharge,
  ratePerUnit (ratePerMinute),
  chargeblePulses (pulses consumed),

  // Plan metadata
  postpaidPlanId, postpaidPlanName, planGroup, planType
}
```

**Persist → Publish:**
```
1. ratedRecordRepository.save(ratedRecord)        // PostgreSQL
2. ratedRecordKafkaProducer.publishRatedRecord(mapToDTO(savedRecord))  // Kafka
```

Kafka publish failure is logged but does **not** roll back the DB save.

### 5.8 CCA-Terminate Response

```protobuf
CCATerminateResponse {
  result_code:       SUCCESS
  session_id:        "<session-id>"
  total_charge:      21.00
  total_duration:    420
  balance_type_used: MONETARY
  final_balance:     79.00
  message:           "Success"
}
```

---

## 6. Data Model Reference

### Key Entities

```
Customers
  ├── customerId, walletBalance, ...
  └── CustPlanMapping (1:N)
        ├── custId, planId, priority
        └── PostpaidPlan
              ├── id, name, plantype, planGroup
              ├── voiceFlag, voiceLimit, voiceType, voiceRatePackageGroup
              └── smsFlag, smsLimit, smstype, smsRatePackageGroup

Balance
  ├── customerId, planId, msisdn
  ├── monetaryAvailable, monetaryReserved, monetaryConsumed
  ├── nonMonetaryAvailable, nonMonetaryReserved, nonMonetaryConsumed
  ├── smsMonetaryConsumed, smsNonMonetaryAvailable, smsNonMonetaryConsumed
  ├── activeBalanceType, activeSmsBalanceType
  ├── currency, quotaUnit
  └── version (optimistic lock)

CallSession (active_sessions)
  ├── sessionId, customerId, msisdn, calledNumber, zone
  ├── planId, planName, groupId, ratePackageId, packageGroupId
  ├── serviceType, sessionState, status
  ├── grantedUnits, consumedUnits, remainingUnits
  ├── reservedAmount, consumedAmount, ratePerMinute
  ├── balanceTypeUsed, reauthCount, lastReauthAt
  ├── nonMonetaryConsumedUnits, monetaryConsumedUnits
  ├── nonMonetaryPulseValue, nonMonetaryPulseUnit, nonMonetaryRoundingMode
  ├── isBifurcatedCall, conversionTimestamp
  ├── ratingContext (JSON)
  └── version (optimistic lock)

Reservation
  ├── sessionId, customerId
  ├── reservedAmount, consumedAmount, refundAmount
  ├── grantedUnits, consumedUnits
  └── status (ACTIVE / SETTLED / RELEASED)

RatedRecord
  ├── ratedRecordId, sessionId, customerId, username
  ├── sessionStartTime, sessionEndTime, sessionDurationSeconds
  ├── serviceType, ratingStatus, ratingDate
  ├── nonMonetaryUsedSeconds, monetaryUsedSeconds, isBifurcatedCall
  ├── ratePackageGroupId, ratePackageGroupName
  ├── ratePackageId, ratePackageName, rateUnit, roundingMode
  ├── totalCharge, overageCharge, ratePerUnit, chargeblePulses
  ├── postpaidPlanId, postpaidPlanName, planGroup, planType
  └── conversionTimestamp, isRefunded, refundReason

Zone
  ├── zoneId, zoneName, prefixPattern, description
  └── minLength, maxLength

RatePackageGroupMapping
  ├── groupId, ratePackageId, zoneMappingId
  ├── packageType (MONETARY / NON_MONETARY)
  ├── pulseValue, pulseUnit, roundingMode
  └── effectiveDate, expiryDate

RatePackage
  ├── id, packageName, ratePerPulse, roundingMode
  └── pulse (FK → PulseManagement)

PulseManagement
  ├── id, pulseValue, pulseUnit
  └── description
```

---

## 7. Flow Diagram

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                           CCR-INITIAL                                       │
│                                                                             │
│  gRPC Request                                                               │
│       │                                                                     │
│       ▼                                                                     │
│  Validate Subscriber ──(fail)──► SUBSCRIBER_NOT_FOUND                       │
│       │                                                                     │
│       ▼                                                                     │
│  Plan Resolution (priority-sorted, voice-enabled)                           │
│       │                                                                     │
│       ├── Zone Lookup (Trie L1/L2/L3)                                      │
│       │     └── prefix match + length validation → zoneName                 │
│       │                                                                     │
│       ├── RatePackageGroupMapping (MONETARY + NON_MONETARY)                 │
│       │                                                                     │
│       └── RatePackage (ratePerPulse, pulse config)                          │
│       │                                                                     │
│       ▼                                                                     │
│  Sync Balance (quota → NON_MONETARY, wallet → MONETARY)                    │
│       │                                                                     │
│       ▼                                                                     │
│  Calculate Granted Units (10% slice, clamped 600–3600s)                    │
│       │                                                                     │
│       ▼                                                                     │
│  Reserve Balance + Create Reservation                                       │
│       │                                                                     │
│       ▼                                                                     │
│  Create Session (PostgreSQL + Redis)                                        │
│       │                                                                     │
│       ▼                                                                     │
│  CCA-Initial { granted_units, balance_type_used, remaining_balance }        │
└─────────────────────────────────────────────────────────────────────────────┘
                              │
                              │  (call in progress, units being consumed)
                              ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                           CCR-UPDATE                                        │
│                                                                             │
│  gRPC Request { session_id, used_units }                                    │
│       │                                                                     │
│       ▼                                                                     │
│  Refresh Session + Update consumed/remaining                                │
│       │                                                                     │
│       ▼                                                                     │
│  remaining% >= 20%?                                                         │
│       │                                                                     │
│   ┌───┴───┐                                                                 │
│   │ YES   │ NO                                                              │
│   │       ▼                                                                 │
│   │  Re-Authorization Triggered                                             │
│   │       │                                                                 │
│   │       ▼                                                                 │
│   │  Balance sufficient?                                                    │
│   │       │                                                                 │
│   │   ┌───┴──────────────────┐                                              │
│   │   │ YES                  │ NO                                           │
│   │   │                      │                                              │
│   │   │                      ├── NON_MONETARY exhausted?                    │
│   │   │                      │     │                                        │
│   │   │                      │     ├── Settle NON_MONETARY                  │
│   │   │                      │     ├── Monetary available?                  │
│   │   │                      │     │    ├── YES → BIFURCATE                 │
│   │   │                      │     │    │    recordConversion()             │
│   │   │                      │     │    │    switch to MONETARY             │
│   │   │                      │     │    │    reauth with monetary slice     │
│   │   │                      │     │    │                                   │
│   │   │                      │     │    └── NO → CALL_SETTLED               │
│   │   │                      │     │         terminate + rated record       │
│   │   │                      │     │                                        │
│   │   │                      │     └── MONETARY exhausted                   │
│   │   │                      │           → INSUFFICIENT_BALANCE             │
│   │   │                      │           → Diameter peer terminates         │
│   │   │                      │                                              │
│   │   ▼                                                                     │
│   │  Calculate new voice slice + reserve + update session                   │
│   │  reauthCount++                                                          │
│   │                                                                         │
│   ▼                                                                         │
│  CCA-Update { granted_units, balance_type_used, remaining_balance }         │
└─────────────────────────────────────────────────────────────────────────────┘
                              │
                              │  (call ends)
                              ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                          CCR-TERMINATE                                      │
│                                                                             │
│  gRPC Request { session_id, total_used_units }                              │
│       │                                                                     │
│       ▼                                                                     │
│  Refresh Session                                                            │
│       │                                                                     │
│       ▼                                                                     │
│  Bifurcated call?                                                           │
│       │                                                                     │
│   ┌───┴───┐                                                                 │
│   │ YES   │ NO                                                              │
│   │       │                                                                 │
│   │ nonMonetaryUnits = session.nonMonetaryConsumedUnits                     │
│   │ monetaryUnits    = totalUsed − nonMonetaryUnits                         │
│   │       │                                                                 │
│   └───┬───┘                                                                 │
│       │                                                                     │
│       ▼                                                                     │
│  Rating Calculation (MONETARY portion only)                                 │
│       │                                                                     │
│       ├── Zone Lookup → RatePackage                                         │
│       ├── duration → pulses (with rounding)                                 │
│       └── totalCharge = pulses × ratePerPulse                               │
│       │                                                                     │
│       ▼                                                                     │
│  Settle Reservation                                                         │
│       │                                                                     │
│       ▼                                                                     │
│  Settle Balance                                                             │
│       ├── Bifurcated: monetary charge from reserved+available               │
│       ├── Pure MONETARY: same                                               │
│       └── Pure NON_MONETARY: deduct units with pulse rounding, refund rest  │
│       │                                                                     │
│       ▼                                                                     │
│  Wallet Deduction + Kafka Event                                             │
│       │                                                                     │
│       ▼                                                                     │
│  Terminate Session (state=TERMINATED, remove from Redis)                    │
│       │                                                                     │
│       ▼                                                                     │
│  Create RatedRecord (PostgreSQL)                                            │
│       │                                                                     │
│       ▼                                                                     │
│  Publish RatedRecord to Kafka                                               │
│       │                                                                     │
│       ▼                                                                     │
│  CCA-Terminate { total_charge, total_duration, final_balance }              │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## Appendix: Key Configuration Constants

| Constant | Value | Purpose |
|---|---|---|
| `REAUTH_THRESHOLD` | 0.20 (20%) | Remaining percentage that triggers re-authorization |
| `VOICE_SLICE_PERCENTAGE` | 0.10 (10%) | Portion of balance to grant per authorization |
| `MIN_GRANTED_UNITS` | 600 s (10 min) | Minimum seconds granted per authorization |
| `MAX_GRANTED_UNITS` | 3600 s (60 min) | Maximum seconds granted per authorization |
| Session Redis TTL | 3600 s (1 h) | Session cache expiry |
| Zone Trie Redis TTL | 3600 s (1 h) | Zone cache expiry |
