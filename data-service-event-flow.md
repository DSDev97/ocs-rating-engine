# OCS Data Service Flow — Complete End-to-End Reference

> **Scope:** This document explains the full lifecycle of a **DATA** rating event inside the OCS microservice — from gRPC-based AAA record ingestion through the entity chain resolution (`CustPlanMapping → PostpaidPlan → CustQuotaDetails`), regex-based rate package matching (NAS IP), pulse-based charge calculation, and RatedRecord publishing. The DATA segment is fully isolated from VOICE and SMS with a dedicated gRPC handler (`ProcessCCRData`), following the same single-event pattern as SMS (`ProcessCCRSms`) but wrapping the existing AAA-to-RatedRecord rating pipeline.

---

## Table of Contents

1. [Architecture Overview (gRPC)](#1-architecture-overview-grpc)
2. [Entity Chain — Subscriber to Quota Resolution](#2-entity-chain--subscriber-to-quota-resolution)
    - 2.1 [CustomerServiceMapping (Entry Point)](#21-customerservicemapping-entry-point)
    - 2.2 [CustPlanMapping (Active Plan Resolution)](#22-custplanmapping-active-plan-resolution)
    - 2.3 [CustQuotaDetails (Quota State)](#23-custquotadetails-quota-state)
    - 2.4 [Complete Chain Diagram](#24-complete-chain-diagram)
3. [Plan Resolution for DATA Service Type](#3-plan-resolution-for-data-service-type)
    - 3.1 [PostpaidPlan DATA Attributes](#31-postpaidplan-data-attributes)
    - 3.2 [DATA Plan Identification](#32-data-plan-identification)
4. [Rate Package Resolution (DATA)](#4-rate-package-resolution-data)
    - 4.1 [RegexRatePackageMapping (NAS IP / Pattern Matching)](#41-regexratepackagemapping-nas-ip--pattern-matching)
    - 4.2 [RatePackageGroupMappingRegistry (In-Memory Cache)](#42-ratepackagegroupmappingregistry-in-memory-cache)
5. [Data Usage Calculation](#5-data-usage-calculation)
6. [Data Rating Engine](#6-data-rating-engine)
    - 6.1 [Plan Mapping Lookup](#61-plan-mapping-lookup)
    - 6.2 [Rate Package Matching](#62-rate-package-matching)
    - 6.3 [Pulse-Based Charge Calculation (DATA quota type)](#63-pulse-based-charge-calculation-data-quota-type)
    - 6.4 [Pulse-Based Charge Calculation (TIME quota type)](#64-pulse-based-charge-calculation-time-quota-type)
    - 6.5 [Rated Record Construction](#65-rated-record-construction)
7. [Quota Update Flow](#7-quota-update-flow)
    - 7.1 [CustQuotaDetails Update Path](#71-custquotadetails-update-path)
    - 7.2 [Quota Reset Mechanism](#72-quota-reset-mechanism)
8. [Rated Record Persistence & Publishing](#8-rated-record-persistence--publishing)
9. [gRPC Handler Design for DATA — Single Event Rating](#9-grpc-handler-design-for-data--single-event-rating)
    - 9.1 [Proto Extension — ProcessCCRData RPC](#91-proto-extension--processccrdata-rpc)
    - 9.2 [Gateway Routing (Dedicated RPC)](#92-gateway-routing-dedicated-rpc)
    - 9.3 [CCRDataRequestHandler](#93-ccrdatarequesthandler)
    - 9.4 [Delegation to RatingEngineService](#94-delegation-to-ratingengineservice)
    - 9.5 [Entity Chain — CPR to RatedRecord](#95-entity-chain--cpr-to-ratedrecord)
    - 9.6 [CCRDataRequest ↔ AAARecordMessage Field Mapping](#96-ccrdatarequest--aaarecordmessage-field-mapping)
    - 9.7 [New Classes Summary](#97-new-classes-summary)
10. [Data Model Reference](#10-data-model-reference)
11. [End-to-End Flow Diagram](#11-end-to-end-flow-diagram)
12. [Voice vs Data vs SMS — Comparison Table](#12-voice-vs-data-vs-sms--comparison-table)

---

## 1. Architecture Overview (gRPC)

The DATA segment is a **single-event rating** flow — each AAA accounting record from a NAS/BRAS/GGSN triggers one rating operation (plan lookup → rate package matching → pulse-based charge calculation → RatedRecord). This is fundamentally different from Voice (multi-stage call session: Initial → Update → Terminate) and aligns with the SMS model (one-shot event).

```
┌───────────────────────────────────────────────────────────────────────┐
│  gRPC — Real-time Ingestion                                           │
│                                                                       │
│  Diameter Peer (Gy/Ro) — NAS / BRAS / GGSN                           │
│       │  gRPC: ProcessCCRData (single request-response)               │
│       │  CCRDataRequest { session_id, cpr_id, nas_ip,                 │
│       │    input_octets, output_octets, gigawords, timestamps }        │
│       ▼                                                               │
│  ┌───────────────────────────────────────────────────────────┐        │
│  │  OCSDiameterGatewayService.processCCRData()                │        │
│  │    → CCRDataRequestHandler.handle(CCRDataRequest)           │        │
│  │      → RatingEngineService.processAAARecord(AAARecordMessage)│       │
│  │        → rateAAARecord → calculateCharges                   │        │
│  │        → RatedRecord.save + publish                         │        │
│  │      ← CCRDataResponse { total_charge, usage_bytes, status }│       │
│  └───────────────────────────────────────────────────────────┘        │
└───────────────────────────────────────────────────────────────────────┘
```

**Key differences from Voice:**
- **Voice** = 3-stage call session (CCR-Initial, CCR-Update, CCR-Terminate) with real-time balance reservation. **Data** = 1-shot rating event per AAA record (like SMS).
- **Voice** uses `BalanceService` (monetary wallet). **Data** uses `RatingEngineService` (CustPlanMapping → PostpaidPlan → RatePackage charge calculation).
- **Voice** uses Zone-based Trie prefix matching. **Data** uses regex/pattern matching on NAS IP via `RatePackageGroupMappingRegistry`.
- **Voice** granted units are in seconds. **Data** rating is on **bytes** (volume) or **seconds** (time-based plans).
- **Voice** supports bifurcation. **Data** does not.

---

## 2. Entity Chain — Subscriber to Quota Resolution

The DATA segment follows a strict entity chain to resolve subscriber-level quota details. Each link is critical for correctly attributing usage to the right plan and quota bucket.

### 2.1 CustomerServiceMapping (Entry Point)

**Table:** `tbltcustomerservicemapping`

**Entity:** `CustomerServiceMapping`

This is the **first lookup** when identifying a subscriber. It maps a network-level identifier (IMSI, MSISDN, or connection) to the internal `custId`.

```
CustomerServiceMapping {
  id              → unique mapping ID
  custId          → internal customer ID (FK to Customers)
  serviceId       → service type identifier
  connectionNo    → physical/virtual connection identifier
  msisdn          → subscriber phone number
  imsi            → IMSI (used for RADIUS subscriber lookup)
  status          → Active / Inactive
  isDeleted       → soft-delete flag
  bandwidth       → allocated bandwidth
  uploadQos       → upload QoS policy
  downloadQos     → download QoS policy
  billingCycle    → billing cycle identifier
  billingType     → PREPAID / POSTPAID
}
```

**Repository lookup for DATA:**
```java
// Primary lookup: IMSI-based (used by CustomerValidationService)
customerServiceMappingRepository.findFirstByImsiAndIsDeleted(imsi, false);

// Alternative: by custId (for listing all services)
customerServiceMappingRepository.findByCustId(custId);

// Alternative: by custId + serviceId (specific service)
customerServiceMappingRepository.findByCustIdAndServiceId(custId, serviceId);
```

**How it's used today:** `CustomerValidationService.resolveCustId()` takes the `subscriberId` (IMSI from RADIUS), queries `findFirstByImsiAndIsDeleted()`, and returns the `custId`. This is the same entry point for Voice, Data, and SMS.

### 2.2 CustPlanMapping (Active Plan Resolution)

**Table:** `TBLCUSTPACKAGEREL` (aliased as `tblcustpackagerel`)

**Entity:** `CustPlanMappping`

Once `custId` is known, the system resolves the **active plan** for the customer. A customer can have multiple plans; the active one is determined by time-range filtering.

```
CustPlanMappping {
  id              → custpackageid (CPR ID — unique plan assignment)
  custid          → customer ID (FK to Customers)
  planId          → FK to PostpaidPlan
  service         → service type string (e.g., "DATA", "VOICE", "SMS")
  startDate       → plan activation date
  endDate         → plan end date (used for active filtering)
  expiryDate      → plan expiry (grace period end)
  status          → plan status
  custPlanStatus  → "Active" / "NewActivation" / "Expired" / "Suspended"
  priority        → priority for multi-plan resolution (100 = highest)
  purchaseType    → "BASE", "Volume Booster", "Bandwidthbooster"
  qospolicyid     → QoS policy assignment
  uploadqos       → upload QoS for this plan
  downloadqos     → download QoS for this plan
  custservicemappingid → FK back to CustomerServiceMapping
  plangroupid     → FK to PlanGroup
  quotaList       → List<CustQuotaDetails> (OneToMany, lazy)
}
```

**Active plan filtering algorithm:**
```
1. Fetch all plan mappings: custPlanMappingRepository.findByCustid(custId)
2. Filter to active plans:
   - custPlanStatus IN ('Active', 'NewActivation')
   - startDate <= now()
   - endDate > now()
3. Sort by priority DESC (100 → 99 → 98...)
4. For DATA: check plan.quotaType == "DATA" or "TIME" and plan.packageGroupId is set
```

**Key query (native, used by findByCprId):**
```sql
SELECT * FROM tblcustpackagerel t
WHERE t.custpackageid = :cprId
AND t.cust_plan_status IN ('Active', 'NewActivation')
```

### 2.3 CustQuotaDetails (Quota State)

**Table:** `tblcustquotadtls`

**Entity:** `CustQuotaDetails`

This entity holds the **actual quota balances** — how much data (or time) the customer has, how much they've consumed, and per-session tracking.

```
CustQuotaDetails {
  id                        → quotadtlsid (primary key)
  planId                    → FK to PostpaidPlan
  custid                    → customer ID
  custPlanMappping          → FK to CustPlanMappping (@ManyToOne, EAGER)

  // Volume quota (DATA)
  totalQuota                → total allocated quota (in quotaUnit)
  usedQuota                 → consumed quota (in quotaUnit)
  quotaUnit                 → "GB", "MB", "KB"
  totalQuotaKB              → total quota converted to KB (normalized)
  usedQuotaKB               → used quota converted to KB

  // Time quota (TIME-based data plans)
  timeTotalQuota            → total time allocation
  timeQuotaUsed             → consumed time
  timeQuotaUnit             → "SECOND", "MINUTE", "HOUR"
  timeTotalQuotaSec         → total time in seconds (normalized)
  timeUsedQuotaSec          → used time in seconds (normalized)

  // Per-session tracking
  currentSessionUsageVolume → current session's volume usage (KB)
  currentSessionUsageTime   → current session's time usage (seconds)

  // Quota configuration
  quotaType                 → "DATA" or "TIME" (from PostpaidPlan.quotatype)
  usageQuotaType            → "TOTAL" or other (how quota is tracked)
  parentQuotaType           → parent quota type for child plans
  ratePackageGroupId        → rate package group for overage rating

  // Reservation / chunk
  isChunkAvailable          → whether chunked quota is available
  reservedQuotaInPer        → reserved quota percentage
  totalReservedQuota        → total reserved quota in KB
  skipQuotaUpdate           → flag to skip quota updates

  // Lifecycle
  lastQuotaReset            → when quota was last reset
  isDelete                  → soft-delete flag
}
```

**Key relationships:**
```
CustQuotaDetails.custPlanMappping → @ManyToOne(EAGER) → CustPlanMappping
  (JoinColumn: custpackageid)
  This means every CustQuotaDetails row is tied to exactly one CustPlanMappping (CPR).

CustPlanMappping.quotaList → @OneToMany(LAZY) → List<CustQuotaDetails>
  (mappedBy: custPlanMappping, ordered by id DESC)
```

**Repository lookups for DATA:**
```java
// By CPR ID (most common for data flow — CPR ID comes from AAA record)
custQuotaDetailsRepository.findByCustPlanMapppingId(cprId);

// By customer ID with active plan join
custQuotaDetailsRepository.findByCustomerId(custId);
// → JPQL: JOIN CustPlanMappping cpm ON ... JOIN PostpaidPlan pp ON ...
//   WHERE custid = :custid AND cpm.custPlanStatus = 'Active' AND cpm.endDate > now()

// Base plan only (excludes top-ups/boosters)
custQuotaDetailsRepository.findBasePlanQuotaByCustid(custId);
// → Excludes purchaseType IN ('Volume Booster', 'Bandwidthbooster')

// All by CPR IDs (batch)
custQuotaDetailsRepository.findAllByCprIdIn(cprIds);
```

### 2.4 Complete Chain Diagram

```
┌───────────────────────────────────────────────────────────────────────────┐
│                     ENTITY CHAIN FOR DATA SERVICE                         │
│                                                                           │
│  ┌─────────────────────────┐                                              │
│  │  CustomerServiceMapping  │  ← Step 1: IMSI/subscriber → custId        │
│  │  (tbltcustomerservicemapping)                                         │
│  │  Key: imsi, msisdn       │                                            │
│  │  Output: custId          │                                            │
│  └───────────┬─────────────┘                                              │
│              │ custId                                                      │
│              ▼                                                             │
│  ┌─────────────────────────┐                                              │
│  │   CustPlanMappping       │  ← Step 2: custId + time range → active CPR│
│  │   (TBLCUSTPACKAGEREL)    │                                            │
│  │   Filter:                │                                            │
│  │     custPlanStatus =     │                                            │
│  │       'Active'           │                                            │
│  │     startDate <= now()   │                                            │
│  │     endDate > now()      │                                            │
│  │   Sort: priority DESC    │                                            │
│  │   Output: cprId, planId  │                                            │
│  └───────────┬──────────────┘                                             │
│              │ cprId (custpackageid)                                      │
│              ▼                                                             │
│  ┌─────────────────────────┐                                              │
│  │   CustQuotaDetails       │  ← Step 3: cprId → quota state             │
│  │   (tblcustquotadtls)     │                                            │
│  │   Key: custpackageid     │                                            │
│  │   Output:                │                                            │
│  │     totalQuota/usedQuota │                                            │
│  │     quotaType (DATA/TIME)│                                            │
│  │     quotaUnit (GB/MB)    │                                            │
│  │     currentSessionUsage  │                                            │
│  │     ratePackageGroupId   │                                            │
│  └─────────────────────────┘                                              │
│                                                                           │
│  ── Side lookup via planId ──                                             │
│  ┌─────────────────────────┐                                              │
│  │   PostpaidPlan           │  ← Plan master: quota limits, rate group   │
│  │   (TBLMPOSTPAIDPLAN)     │                                            │
│  │   Key fields for DATA:   │                                            │
│  │     quota, quotaUnit     │                                            │
│  │     quotatype (DATA/TIME)│                                            │
│  │     packageGroupId       │                                            │
│  │     dataRatePackageGroup │                                            │
│  │     allowOverUsage       │                                            │
│  │     uploadQOS, downloadQOS│                                           │
│  │     chunk, usageQuotaType│                                            │
│  └─────────────────────────┘                                              │
└───────────────────────────────────────────────────────────────────────────┘
```

---

## 3. Plan Resolution for DATA Service Type

### 3.1 PostpaidPlan DATA Attributes

The `PostpaidPlan` entity (table: `TBLMPOSTPAIDPLAN`) contains DATA-specific fields:

| Field | Type | Purpose |
|---|---|---|
| `quota` | `Long` | Total data quota (in `quotaUnit`) |
| `quotaUnit` | `String` | Unit: "GB", "MB", "KB" |
| `quotatype` | `String` | "DATA" (volume-based) or "TIME" (time-based) |
| `packageGroupId` | `Long` | Rate package group for **data overage** rating |
| `dataRatePackageGroup` | `Long` | Rate package group specifically for data (newer field) |
| `allowOverUsage` | `Boolean` | Whether overage charges apply when quota is exhausted |
| `uploadQOS` | `String` | Upload QoS bandwidth cap |
| `downloadQOS` | `String` | Download QoS bandwidth cap |
| `uploadTs` | `String` | Upload traffic shaping |
| `downloadTs` | `String` | Download traffic shaping |
| `chunk` | `Double` | Chunked quota allocation size |
| `usageQuotaType` | `String` | "TOTAL" or incremental usage type |
| `quotaResetInterval` | `String` | "MONTHLY", "DAILY", etc. |
| `dbr` | `Double` | Data burst rate |
| `dataCategory` | `String` | Category of data plan |

### 3.2 DATA Plan Identification

Unlike Voice (which checks `voiceFlag`, `voiceLimit`, `voiceType`, `voiceRatePackageGroup`), DATA plan identification works differently:

```
Current DATA plan identification (RatingEngineService.rateAAARecord):

1. AAA record arrives with cprId embedded
2. custPlanMapppingRepository.findByCprId(Long.valueOf(cprId))
   → Returns active CustPlanMappping (filtered by cust_plan_status IN ('Active','NewActivation'))
3. postpaidPlanRepo.findById(planMapping.getPlanId())
   → Returns PostpaidPlan
4. Check postpaidPlan.getQuotatype():
   ├── "DATA" → Volume-based rating (bytes → pulse unit → charges)
   └── "TIME" → Time-based rating (seconds → pulse unit → charges)
5. Check postpaidPlan.getAllowOverUsage():
   ├── true → Proceed with overage rating
   └── false → Skip rating (set total charge = 0)
```

**Note:** The current data flow does NOT use priority-based plan resolution like Voice. Instead, the `cprId` is embedded in the AAA record at session start (by the RADIUS server), so the plan is already determined before the CDR arrives.

---

## 4. Rate Package Resolution (DATA)

### 4.1 RegexRatePackageMapping (NAS IP / Pattern Matching)

**Voice** uses Zone-based Trie prefix matching on the called number.
**Data** uses **regex/pattern matching** on the NAS IP address (or other checked attributes).

```
RatePackageGroupMapping {
  groupId          → package group ID (from PostpaidPlan.packageGroupId)
  ratePackageId    → FK to RatePackage
  checkedItem      → regex pattern (e.g., NAS IP pattern, "10.0.0.*", or exact match)
  packageType      → MONETARY / NON_MONETARY
  zoneMappingId    → zone reference (less relevant for data)
  pulseValue       → pulse size (for NON_MONETARY)
  pulseUnit        → pulse unit (for NON_MONETARY)
  roundingMode     → UPPER / DEFAULT / LOWER
}
```

The `checkedItem` field is matched against attributes of the AAA record (primarily NAS IP):

```java
// RegexRatePackageMapping.matches()
public boolean matches(AbstractRate record) {
    return CheckedItemMatcher.matches(checkedItem, getInstance(record));
}
```

### 4.2 RatePackageGroupMappingRegistry (In-Memory Cache)

```
Registry initialization (@PostConstruct):
  1. Load ALL RatePackageGroupMapping rows from DB
  2. For each mapping:
     - Load associated RatePackage
     - Create RegexRatePackageMapping(checkedItem, ratePackage)
     - Store in ConcurrentHashMap<Long, CopyOnWriteArrayList<RegexRatePackageMapping>>
       key = groupId, value = list of regex mappings

Lookup at rating time:
  CopyOnWriteArrayList<RegexRatePackageMapping> mappings =
      registry.getRatePackageMappingsByGroupId(postpaidPlan.getPackageGroupId());

  for (RegexRatePackageMapping mapping : mappings):
      if (mapping.matches(aaaRecord)):
          ratePackage = mapping.getRatePackage()
          break
```

**Key characteristics:**
- Thread-safe: `ConcurrentHashMap` + `CopyOnWriteArrayList`
- Initialized at startup, refreshed on admin API changes
- Match order matters: first matching `checkedItem` wins

---

## 5. Data Usage Calculation

**Validation rules (AAARecordMessage.isValid()):**
```
isValid() = true when ALL of:
  - customerId != null
  - username != null && !empty
  - sessionId != null && !empty
  - nasIp != null && !empty
  - sessionStartTime != null
  - sessionEndTime != null
  - sessionEndTime.isAfter(sessionStartTime)
  - totalDataUsageBytes != null && >= 0
  - cprId != null
```

```java
// If totalDataUsageBytes is not pre-computed:
totalDataUsageBytes = acctInputOctets + acctOutputOctets

// Gigaword overflow handling (4 GB counter wraparound):
if (acctInputGigawords != null):
    additionalInput = acctInputGigawords × 4 × 1,073,741,824 (BYTES_IN_GB)
    totalDataUsageBytes += additionalInput

if (acctOutputGigawords != null):
    additionalOutput = acctOutputGigawords × 4 × 1,073,741,824
    totalDataUsageBytes += additionalOutput

// Derived fields:
totalDataUsageMB = totalDataUsageBytes / 1,048,576
totalDataUsageGB = totalDataUsageBytes / 1,073,741,824
```

**Session duration:**
```java
sessionDurationSeconds = Duration.between(sessionStartTime, sessionEndTime).getSeconds()
```

---

## 6. Data Rating Engine

**Service:** `RatingEngineService.processAAARecord()` → `rateAAARecord()`

### 6.1 Plan Mapping Lookup

```
1. custPlanMapppingRepository.findByCprId(Long.valueOf(aaaRecord.getCprId()))
   → CustPlanMappping planMapping (active plan, filtered by status)
   → If null: create ErrorRatedRecord (PLAN_MAPPING_MISSING)

2. postpaidPlanRepo.findById(planMapping.getPlanId())
   → PostpaidPlan postpaidPlan
   → If null: create ErrorRatedRecord (POSTPAID_PLAN_NOT_FOUND)
```

### 6.2 Rate Package Matching

```
1. Get package group ID: postpaidPlan.getPackageGroupId()

2. Check allowOverUsage flag:
   if (!postpaidPlan.getAllowOverUsage()):
       → create ErrorRatedRecord (ALLOW_OVER_USAGE_DISABLED)
       → return null (no charge)

3. Load regex mappings from registry:
   mappings = ratePackageGroupMappingRegistry
       .getRatePackageMappingsByGroupId(postpaidPlan.getPackageGroupId())

   → If null: create ErrorRatedRecord (RATE_PACKAGE_MAPPING_NOT_FOUND)

4. Match against AAA record:
   for (RegexRatePackageMapping mapping : mappings):
       if (mapping.matches(aaaRecord)):
           ratePackage = mapping.getRatePackage()
           break

   → If no match or deleted: create ErrorRatedRecord (RATE_PACKAGE_NOT_AVAILABLE)
```

### 6.3 Pulse-Based Charge Calculation (DATA quota type)

When `postpaidPlan.getQuotatype() == "DATA"`:

```
1. totalDataUsageBytes = aaaRecord.getTotalDataUsageBytes()
   (includes gigaword overflow adjustment)

2. Convert bytes to pulse unit:
   totalUsage = UnitConverter.convertBytesToUnit(totalDataUsageBytes, pulse.getPulseUnit())
   // e.g., if pulseUnit = "MB": totalUsage = bytes / 1,048,576
   // e.g., if pulseUnit = "GB": totalUsage = bytes / 1,073,741,824

3. Calculate pulses consumed:
   consumedPulses = UnitConverter.calculatePulses(
       totalUsage.longValue(),
       pulseSize.longValue(),
       ratePackage.getRoundingMode()
   )
   // UPPER: ceil(totalUsage / pulseSize)
   // DEFAULT: round(totalUsage / pulseSize)
   // LOWER: floor(totalUsage / pulseSize)

4. totalCharge = consumedPulses × ratePerPulse
```

**Example:**
```
totalDataUsageBytes = 5,242,880,000 (≈4.88 GB)
pulseUnit = "MB", pulseValue = 100, ratePerPulse = 0.50, roundingMode = "UPPER"

→ totalUsage = 5,242,880,000 / 1,048,576 = 5000 MB
→ consumedPulses = ceil(5000 / 100) = 50 pulses
→ totalCharge = 50 × 0.50 = 25.00
```

### 6.4 Pulse-Based Charge Calculation (TIME quota type)

When `postpaidPlan.getQuotatype() == "TIME"`:

```
1. sessionTimeSeconds = aaaRecord.getAcctSessionTime()

2. Convert seconds to pulse unit:
   totalUsage = UnitConverter.convertSecondsToTimeUnit(sessionTimeSeconds, pulse.getPulseUnit())
   // e.g., if pulseUnit = "MINUTE": totalUsage = seconds / 60

3. Calculate pulses:
   consumedPulses = UnitConverter.calculateTimePulses(totalUsage, pulseSize, roundingMode)

4. totalCharge = consumedPulses × ratePerPulse
```

### 6.5 Rated Record Construction

```
RatedRecord {
  // Identity
  sessionId, customerId, username, nasIp,

  // Timing
  sessionStartTime, sessionEndTime, sessionDurationSeconds,

  // Data usage
  totalDataUsageBytes,

  // Plan metadata (frozen)
  postpaidPlanId     = postpaidPlan.getId(),
  postpaidPlanName   = postpaidPlan.getName(),
  planGroup          = postpaidPlan.getPlanGroup(),
  planType           = postpaidPlan.getPlantype(),

  // Rate package metadata (frozen)
  ratePackageId      = ratePackage.getId(),
  ratePackageName    = ratePackage.getPackageName(),
  ratePackageGroupId = postpaidPlan.getPackageGroupId(),
  ratePerUnit        = ratePackage.getRatePerPulse(),
  rateUnit           = pulse.getPulseUnit(),
  roundingMode       = ratePackage.getRoundingMode(),
  chargeblePulses    = ratePackage.getConsumedPulses(),

  // Charges
  totalCharge        = ratingResult.getTotalCharge(),
  overageCharge      = ratingResult.getOverageCharge(),
  usagePercentage    = 100%,

  // Usage breakdown
  includedQuotaGB    = 0 (no included quota in overage rating),
  includedQuotaMB    = 0,

  // Status
  ratingStatus       = "RATED",
  ratingDate         = now(),
  ratedBy            = "RATING_ENGINE"
}
```

---

## 7. Quota Update Flow

### 7.1 CustQuotaDetails Update Path

Quota updates happen through a REST API endpoint and through the AAA processing pipeline:

**REST API path (`CustQuotaUpdateController`):**
```
GET /updateCustQuotaDetails?custId={custId}&cprId={cprId}
    │
    ▼
CustomerServiceImpl.updateCustQuotaDetails(custId, cprId)
    │
    ├── If cprId provided:
    │   custPlanMappingRepository.findById(cprId)
    │   → updateCustPlanQuota(cprId)
    │
    └── If cprId not provided:
        custPlanMappingRepository.findAllByCustid(custId)
        → getActivePlansFromAllPlans()
            Filter: startDate <= now() AND endDate >= now()
        → updateCustPlanQuota(cprId) for first active plan
```

**`updateCustPlanQuota(cprId)` resets quota:**
```java
CustQuotaDetails custQuotaDetails = custQuotaDetailsRepository.findByCustPlanMapppingId(cprId);
custQuotaDetails.setUsedQuota(0.0);
custQuotaDetails.setCurrentSessionUsageVolume(0.0);
custQuotaDetails.setCurrentSessionUsageTime(0.0);
custQuotaDetailsRepository.save(custQuotaDetails);
```

**Quota creation on plan assignment (`getCustQuotaList`):**
```java
CustQuotaDetails quotaDetails = new CustQuotaDetails();
quotaDetails.setId(custQuotaDetailsRepository.getNextQuotaId());
quotaDetails.setCustid(customers.getId());
quotaDetails.setPlanId(plan.getId().longValue());
quotaDetails.setCustPlanMappping(mapping);
quotaDetails.setTotalQuota(plan.getQuota().doubleValue());
quotaDetails.setQuotaType(plan.getQuotatype());
quotaDetails.setQuotaUnit(plan.getQuotaUnit());

// Convert to KB for normalized storage:
if (quotaUnit == "GB"):
    totalQuotaKB = quota × 1024 × 1024
elif (quotaUnit == "MB"):
    totalQuotaKB = quota × 1024
else:
    totalQuotaKB = quota

quotaDetails.setTotalQuotaKB(totalQuotaKB);
custQuotaDetailsRepository.save(quotaDetails);
```

### 7.2 Quota Reset Mechanism

Quota reset is governed by `PostpaidPlan.quotaResetInterval` and tracked by `CustQuotaDetails.lastQuotaReset`:

```
Reset intervals:
  - MONTHLY: Reset on 1st of each month
  - DAILY: Reset every day
  - WEEKLY: Reset every Monday
  - PLAN_VALIDITY: Reset when plan renews

Reset process:
  1. CronJob or admin API triggers updateCustQuotaDetails
  2. usedQuota → 0
  3. currentSessionUsageVolume → 0
  4. currentSessionUsageTime → 0
  5. lastQuotaReset → now()
```

---

## 8. Rated Record Persistence & Publishing

**After rating:**

```
1. Save raw AAA record:
   aaaRecord = aaaRecordRepository.save(aaaRecord)
   → tblt_aaa_record (PostgreSQL)

2. Save rated record:
   ratedRecord = ratedRecordRepository.save(ratedRecord)
   → tblt_rated_record (PostgreSQL)

3. Publish rated record:
   pushRecordToKafka.pushRecordToActiveTopics(ratedRecord)
   → Iterates all enabled RatedRecordDistribution entries
   → For each: sends RatedRecord to configured topic

4. Update AAA record status:
   aaaRecord.setProcessingStatus("RATED")
   aaaRecordRepository.save(aaaRecord)
```

**Distribution registry:**
```
RatedRecordDistributionRegistry:
  → List<RatedRecordDistribution> loaded from DB
  → Each entry: { topicName, key, enabled }
  → Only enabled distributions receive the record
```

**Error handling:**
- Rating failure → `ErrorRatedRecord` saved with checkpoint reason
- Publish failure → logged but does NOT roll back DB save (graceful degradation)
- AAA record status set to "ERROR" on failure

---

## 9. gRPC Handler Design for DATA — Single Event Rating

DATA is a **single-event rating** flow — each AAA record triggers one rating operation. This mirrors the SMS pattern (`ProcessCCRSms` → `CCRSmsRequestHandler` → one-shot response) but wraps the existing `RatingEngineService.processAAARecord()` pipeline. No multi-stage session management (Initial/Update/Terminate) is involved.

### 9.1 Proto Extension — ProcessCCRData RPC

A new dedicated RPC is added to the proto — following the same pattern as `ProcessCCRSms` which has its own separate RPC rather than sharing with Voice:

```protobuf
// In ocs_service.proto — add new RPC to existing service:
service OCSDiameterGateway {
  rpc ProcessCCRInitial(CCRInitialRequest) returns (CCAInitialResponse);      // Voice
  rpc ProcessCCRUpdate(CCRUpdateRequest) returns (CCAUpdateResponse);         // Voice
  rpc ProcessCCRTerminate(CCRTerminateRequest) returns (CCATerminateResponse); // Voice
  rpc ProcessCCRSms(CCRSmsRequest) returns (CCASmsResponse);                  // SMS
  rpc ProcessCCRSmsRefund(CCRSmsRefundRequest) returns (CCASmsRefundResponse); // SMS refund
  rpc ProcessCCRData(CCRDataRequest) returns (CCRDataResponse);               // DATA ◄── NEW
}
```

**New proto messages:**

```protobuf
// CCR-DATA Request — carries all RADIUS AAA attributes needed for rating
message CCRDataRequest {
  string session_id = 1;           // RADIUS Acct-Session-Id
  int32 customer_id = 2;           // custId (from RADIUS CDR)
  string username = 3;             // RADIUS User-Name (IMSI/subscriber)
  string nas_ip = 4;               // NAS-IP-Address (for regex rate matching)
  string nas_port = 5;             // NAS-Port
  string framed_ip_address = 6;    // Framed-IP-Address
  int64 cpr_id = 7;               // custpackageid (CPR ID for plan resolution)
  string input_octets = 8;        // Acct-Input-Octets
  string output_octets = 9;       // Acct-Output-Octets
  string input_gigawords = 10;    // Acct-Input-Gigawords
  string output_gigawords = 11;   // Acct-Output-Gigawords
  int64 session_start_time = 12;  // epoch millis (createdate from CDR)
  int64 session_end_time = 13;    // epoch millis (lastmodificationdate)
  string acct_session_time = 14;  // Acct-Session-Time (for TIME-based plans)
  string acct_status_type = 15;   // Acct-Status-Type (Stop, Interim-Update, etc.)
  string mac_address = 16;        // Calling-Station-Id
  int64 timestamp = 17;           // request timestamp
}

// CCR-DATA Response — returns rating result
message CCRDataResponse {
  ResultCode result_code = 1;
  string session_id = 2;
  double total_charge = 3;         // monetary charge for this AAA record
  double total_data_usage_mb = 4;  // total data rated (MB)
  double total_data_usage_gb = 5;  // total data rated (GB)
  int64 session_duration_seconds = 6;
  string rate_package_name = 7;    // matched rate package
  string quota_type = 8;           // "DATA" or "TIME"
  double rate_per_pulse = 9;
  int64 consumed_pulses = 10;
  string checkpoint = 11;          // error checkpoint if rating failed
  string message = 12;
}
```

**Why a dedicated RPC instead of reusing CCR-Initial with `service_type: DATA`:**
- DATA rating requires RADIUS-specific attributes (NAS IP, octets, gigawords, session times, CPR ID) that are not in `CCRInitialRequest`
- DATA is a single event — not a multi-stage session requiring Update/Terminate
- Mirrors the SMS pattern: `ProcessCCRSms` is its own RPC with its own request/response messages
- Keeps the proto clean: Voice messages stay voice-specific, DATA messages carry RADIUS attributes

---

### 9.2 Gateway Routing (Dedicated RPC)

Since `ProcessCCRData` is its own RPC, no service-type routing is needed — it maps directly to the handler:

```java
@Service
@RequiredArgsConstructor
public class OCSDiameterGatewayService extends OCSDiameterGatewayGrpc.OCSDiameterGatewayImplBase {

    // Existing handlers
    private final CCRInitialRequestHandler ccrInitialHandler;   // Voice
    private final CCRSmsRequestHandler ccrSmsHandler;            // SMS
    // NEW
    private final CCRDataRequestHandler ccrDataHandler;          // DATA

    // ... existing Voice/SMS RPCs ...

    @Override
    public void processCCRData(CCRDataRequest request, StreamObserver<CCRDataResponse> observer) {
        try {
            CCRDataResponse response = ccrDataHandler.handle(request);
            observer.onNext(response);
            observer.onCompleted();
        } catch (Exception e) {
            log.error("[gRPC-DATA] Error: {}", e.getMessage(), e);
            observer.onError(Status.INTERNAL.withDescription(e.getMessage()).asException());
        }
    }
}
```

---

### 9.3 CCRDataRequestHandler

A single handler — like `CCRSmsRequestHandler` — that converts the gRPC request into an `AAARecordMessage`, delegates to the existing `RatingEngineService`, and returns the rating result.

```java
@Service
@RequiredArgsConstructor
@Slf4j
public class CCRDataRequestHandler implements CCRRequestHandler<CCRDataRequest, CCRDataResponse> {

    private final RatingEngineService ratingEngineService;

    @Override
    public CCRDataResponse handle(CCRDataRequest request) {
        log.info("[CCR-DATA] Processing: session={}, cprId={}, nasIp={}",
            request.getSessionId(), request.getCprId(), request.getNasIp());

        // Step 1: Convert gRPC request → AAARecordMessage
        AAARecordMessage message = mapRequestToAAARecordMessage(request);

        // Step 2: Validate
        if (!message.isValid()) {
            log.error("[CCR-DATA] Invalid request: {}", message.getValidationErrorMessage());
            return buildErrorResponse(request.getSessionId(),
                ResultCode.INTERNAL_ERROR, message.getValidationErrorMessage());
        }

        // Step 3: Calculate derived fields
        message.calculateDataUsage();
        message.calculateSessionDuration();

        // Step 4: Delegate to existing rating pipeline
        //   processAAARecord() handles:
        //     a. Save raw AAARecord to PostgreSQL
        //     b. rateAAARecord() → entity chain (CPR → Plan → RatePackage)
        //     c. calculateCharges() → pulse-based rating
        //     d. Save RatedRecord to PostgreSQL
        //     e. Publish RatedRecord to Kafka
        ratingEngineService.processAAARecord(message);

        // Step 5: Build response
        //   The rated record is persisted; we return a summary
        log.info("[CCR-DATA] SUCCESS: session={}, usageMB={}, duration={}s",
            request.getSessionId(),
            message.getTotalDataUsageMB(),
            message.getSessionDurationSeconds());

        return CCRDataResponse.newBuilder()
            .setResultCode(ResultCode.SUCCESS)
            .setSessionId(request.getSessionId())
            .setTotalDataUsageMb(
                message.getTotalDataUsageMB() != null
                    ? message.getTotalDataUsageMB().doubleValue() : 0.0)
            .setTotalDataUsageGb(
                message.getTotalDataUsageGB() != null
                    ? message.getTotalDataUsageGB().doubleValue() : 0.0)
            .setSessionDurationSeconds(
                message.getSessionDurationSeconds() != null
                    ? message.getSessionDurationSeconds() : 0)
            .setMessage("DATA rating completed")
            .build();
    }

    /**
     * Maps CCRDataRequest → AAARecordMessage
     * Same field mapping used by AAARecordMapper.fromRadiusCdr()
     */
    private AAARecordMessage mapRequestToAAARecordMessage(CCRDataRequest request) {
        AAARecordMessage msg = new AAARecordMessage();
        msg.setSessionId(request.getSessionId());
        msg.setCustomerId(request.getCustomerId());
        msg.setUsername(request.getUsername());
        msg.setNasIp(request.getNasIp());
        msg.setNasPort(request.getNasPort());
        msg.setFramedIpAddress(request.getFramedIpAddress());
        msg.setCprId(request.getCprId());
        msg.setAcctInputOctets(request.getInputOctets());
        msg.setAcctOutputOctets(request.getOutputOctets());
        msg.setAcctInputGigawords(request.getInputGigawords());
        msg.setAcctOutputGigawords(request.getOutputGigawords());
        msg.setAcctSessionTime(request.getAcctSessionTime());
        msg.setAcctStatusType(request.getAcctStatusType());
        msg.setMacAddress(request.getMacAddress());

        // Epoch millis → LocalDateTime
        if (request.getSessionStartTime() > 0) {
            msg.setSessionStartTime(LocalDateTime.ofInstant(
                Instant.ofEpochMilli(request.getSessionStartTime()), ZoneOffset.UTC));
        }
        if (request.getSessionEndTime() > 0) {
            msg.setSessionEndTime(LocalDateTime.ofInstant(
                Instant.ofEpochMilli(request.getSessionEndTime()), ZoneOffset.UTC));
        }

        msg.setMessageTimestamp(LocalDateTime.now());
        msg.setSourceSystem("gRPC"); // Distinguish from Kafka source
        return msg;
    }

    private CCRDataResponse buildErrorResponse(String sessionId, ResultCode code, String message) {
        return CCRDataResponse.newBuilder()
            .setResultCode(code)
            .setSessionId(sessionId)
            .setTotalCharge(0.0)
            .setCheckpoint(message)
            .setMessage(code.name() + ": " + message)
            .build();
    }
}
```

---

### 9.4 Delegation to RatingEngineService

The handler delegates all rating logic to the existing `RatingEngineService.processAAARecord()` — the same pipeline used by the Kafka consumer. This ensures consistent behavior across both ingestion paths:

```
CCRDataRequestHandler.handle()
    │
    ├─ mapRequestToAAARecordMessage()  ← gRPC request → AAARecordMessage
    │
    └─ RatingEngineService.processAAARecord(message)
        │
        ├─ 1. message.calculateDataUsage()      ← inputOctets + outputOctets + gigawords
        ├─ 2. message.calculateSessionDuration() ← between(start, end)
        ├─ 3. EntityMapper.convertAAARecordMessageToAAARecord()  ← save raw AAARecord
        │
        └─ 4. rateAAARecord(aaaRecord)
            │
            ├─ custPlanMapppingRepository.findByCprId(cprId)
            │   → CustPlanMapping (active plan check)
            │
            ├─ postpaidPlanRepo.findById(planMapping.getPlanId())
            │   → PostpaidPlan { quotatype, packageGroupId, allowOverUsage }
            │
            ├─ if (!allowOverUsage) → ErrorRatedRecord, return null
            │
            ├─ ratePackageGroupMappingRegistry
            │   .getRatePackageMappingsByGroupId(packageGroupId)
            │   → for each RegexRatePackageMapping:
            │       if (mapping.matches(aaaRecord))  ← NAS IP regex
            │           ratePackage = mapping.getRatePackage()
            │
            ├─ calculateCharges(aaaRecord, ratePackage, postpaidPlan)
            │   → if quotatype == "DATA":
            │       totalUsage = bytes → convertToUnit(pulseUnit)
            │       pulses = calculatePulses(totalUsage, pulseSize, roundingMode)
            │       totalCharge = pulses × ratePerPulse
            │   → if quotatype == "TIME":
            │       totalUsage = seconds → convertToUnit(pulseUnit)
            │       pulses = calculateTimePulses(totalUsage, pulseSize, roundingMode)
            │       totalCharge = pulses × ratePerPulse
            │
            ├─ EntityMapper.createRateRecord() → RatedRecord
            ├─ ratedRecordRepository.save(ratedRecord)
            ├─ pushRecordToKafka.pushRecordToActiveTopics(ratedRecord)
            └─ aaaRecord.setProcessingStatus("RATED")
```

---

### 9.5 Entity Chain — CPR to RatedRecord

The rating pipeline resolves entities in a strict chain starting from the CPR ID carried in the RADIUS CDR:

```
RADIUS CDR (cprId embedded by RADIUS server)
    │
    ▼
CustPlanMapping.findByCprId(cprId)
    WHERE custpackageid = :cprId
    AND cust_plan_status IN ('Active', 'NewActivation')
    │
    ├── planId ─────────────────────────────────────────────┐
    │                                                      ▼
    │                                    PostpaidPlan.findById(planId)
    │                                       ├── quotatype: "DATA" or "TIME"
    │                                       ├── packageGroupId → rate package group
    │                                       └── allowOverUsage → proceed or create ErrorRatedRecord
    │
    └── id (cprId) ──→ already used above

PostpaidPlan.packageGroupId
    │
    ▼
RatePackageGroupMappingRegistry.getRatePackageMappingsByGroupId(groupId)
    → List<RegexRatePackageMapping>
    │
    ▼
for each mapping:
    mapping.matches(aaaRecord)  ← regex match on NAS IP
        → if match: RatePackage { pulse, ratePerPulse, roundingMode }
    │
    ▼
calculateCharges(record, ratePackage, postpaidPlan)
    → pulses × ratePerPulse = totalCharge
    │
    ▼
RatedRecord { totalCharge, ratePackage, plan metadata, usage }
    → Save to PostgreSQL
    → Publish to Kafka
```

---

### 9.6 CCRDataRequest ↔ AAARecordMessage Field Mapping

The `mapRequestToAAARecordMessage()` method mirrors `AAARecordMapper.fromRadiusCdr()`:

| CCRDataRequest Field | AAARecordMessage Field | RADIUS Attribute |
|---|---|---|
| `session_id` | `sessionId` | `Acct-Session-Id` |
| `customer_id` | `customerId` | `custid` |
| `username` | `username` | `User-Name` |
| `nas_ip` | `nasIp` | `NAS-IP-Address` |
| `nas_port` | `nasPort` | `NAS-Port` |
| `framed_ip_address` | `framedIpAddress` | `Framed-IP-Address` |
| `cpr_id` | `cprId` | `cprid` |
| `input_octets` | `acctInputOctets` | `Acct-Input-Octets` |
| `output_octets` | `acctOutputOctets` | `Acct-Output-Octets` |
| `input_gigawords` | `acctInputGigawords` | `Acct-Input-Gigawords` |
| `output_gigawords` | `acctOutputGigawords` | `Acct-Output-Gigawords` |
| `session_start_time` | `sessionStartTime` | `createdate` (epoch millis) |
| `session_end_time` | `sessionEndTime` | `lastmodificationdate` |
| `acct_session_time` | `acctSessionTime` | `Acct-Session-Time` |
| `acct_status_type` | `acctStatusType` | `Acct-Status-Type` |
| `mac_address` | `macAddress` | `Calling-Station-Id` |

---

### 9.7 New Classes Summary

| Class | Package | Role |
|---|---|---|
| `CCRDataRequestHandler` | `com.telco_ocs.OCS.grpc.handlers` | gRPC handler: CCRDataRequest → AAARecordMessage → RatingEngineService |

**Proto additions:**
- `CCRDataRequest` message (17 fields — all RADIUS AAA attributes)
- `CCRDataResponse` message (12 fields — rating result)
- `ProcessCCRData` RPC in `OCSDiameterGateway` service

**Modifications required:**
- `ocs_service.proto` — add `ProcessCCRData` RPC + `CCRDataRequest`/`CCRDataResponse` messages
- `OCSDiameterGatewayService` — implement `processCCRData()` method

---


## 10. Data Model Reference

### Key Entities (DATA-specific)

```
CustomerServiceMapping (tbltcustomerservicemapping)
  ├── id, custId, serviceId
  ├── connectionNo, msisdn, imsi
  ├── bandwidth, uploadQos, downloadQos
  ├── billingCycle, billingType, status
  └── isDeleted

CustPlanMappping (TBLCUSTPACKAGEREL)
  ├── id (custpackageid / CPR ID), custid, planId
  ├── service, startDate, endDate, expiryDate
  ├── custPlanStatus, priority, purchaseType
  ├── qospolicyid, uploadqos, downloadqos
  ├── custservicemappingid → FK to CustomerServiceMapping
  ├── plangroupid → FK to PlanGroup
  └── quotaList → List<CustQuotaDetails>

CustQuotaDetails (tblcustquotadtls)
  ├── id (quotadtlsid), planId, custid
  ├── custPlanMappping → FK to CustPlanMappping
  ├── totalQuota, usedQuota, quotaUnit
  ├── totalQuotaKB, usedQuotaKB
  ├── timeTotalQuota, timeQuotaUsed, timeQuotaUnit
  ├── timeTotalQuotaSec, timeUsedQuotaSec
  ├── currentSessionUsageVolume, currentSessionUsageTime
  ├── quotaType, usageQuotaType, parentQuotaType
  ├── ratePackageGroupId
  ├── isChunkAvailable, reservedQuotaInPer, totalReservedQuota
  ├── skipQuotaUpdate, lastQuotaReset
  └── isDelete

PostpaidPlan (TBLMPOSTPAIDPLAN)
  ├── id, name, code, desc, category
  ├── quota, quotaUnit, quotatype (DATA/TIME)
  ├── packageGroupId, dataRatePackageGroup
  ├── allowOverUsage, chunk, usageQuotaType
  ├── uploadQOS, downloadQOS, uploadTs, downloadTs
  ├── dbr, dataCategory, quotaResetInterval
  ├── voiceFlag, voiceRatePackageGroup (for voice)
  ├── smsFlag, smsRatePackageGroup (for SMS)
  └── planGroup, plantype, validity

AAARecord (tblt_aaa_record)
  ├── aaaRecordId, sessionId, customerId, username
  ├── nasIp, nasPort, framedIpAddress, macAddress
  ├── inputOctets, outputOctets, totalDataUsageBytes/MB/GB
  ├── sessionStartTime, sessionEndTime, sessionDurationSeconds
  ├── acctStatusType, acctSessionTime
  ├── acctInputGigawords, acctOutputGigawords
  ├── processingStatus (PENDING/PROCESSING/RATED/ERROR)
  └── cprId

RatedRecord (tblt_rated_record)
  ├── ratedRecordId, aaaRecordId, sessionId, customerId, username
  ├── totalDataUsageBytes, sessionStartTime, sessionEndTime
  ├── postpaidPlanId, postpaidPlanName, planGroup, planType
  ├── ratePackageId, ratePackageName, ratePackageGroupId
  ├── ratePerUnit, rateUnit, roundingMode, chargeblePulses
  ├── totalCharge, overageCharge, taxAmount
  ├── usagePercentage, ratingStatus, ratingDate
  └── version (optimistic lock)

RatePackageGroupMapping (tblt_rate_package_group_mapping)
  ├── id (mapping_id), groupId, ratePackageId
  ├── checkedItem (regex pattern for NAS IP matching)
  ├── zoneMappingId, packageType (MONETARY/NON_MONETARY)
  ├── pulseValue, pulseUnit, roundingMode
  └── effectiveDate, expiryDate

RatePackage (tblm_rate_package)
  ├── id, packageName, serviceType (DATA/TIME/VOICE)
  ├── packageType (MONETARY/NON_MONETARY)
  ├── pulse → FK to PulseManagement
  ├── ratePerPulse, roundingMode, isPulseApplied
  └── isDeleted
```

---

## 11. End-to-End Flow Diagram

```
┌───────────────────────────────────────────────────────────────────────────────┐
│              DATA RATING EVENT — END-TO-END FLOW                              │
│                                                                               │
│  ┌─ Path A: gRPC ──────────────────────────────────────────────────────────┐  │
│  │                                                                         │  │
│  │  Diameter Peer (Gy/Ro) — NAS / BRAS / GGSN                             │  │
│  │       │  gRPC: ProcessCCRData (single request-response)                 │  │
│  │       │  CCRDataRequest { session_id, cpr_id, nas_ip,                   │  │
│  │       │    input_octets, output_octets, gigawords, timestamps }          │  │
│  │       ▼                                                                 │  │
│  │  ┌────────────────────────────────────────────────────────────────┐     │  │
│  │  │  OCSDiameterGatewayService.processCCRData()                     │     │  │
│  │  │    → CCRDataRequestHandler.handle(CCRDataRequest)                │     │  │
│  │  └──────────────────────────┬─────────────────────────────────────┘     │  │
│  │                              │                                          │  │
│  │                              ▼                                          │  │
│  │  ┌────────────────────────────────────────────────────────────────┐     │  │
│  │  │  CCRDataRequestHandler                                          │     │  │
│  │  │                                                                 │     │  │
│  │  │  1. mapRequestToAAARecordMessage(CCRDataRequest)                │     │  │
│  │  │     → AAARecordMessage { sessionId, customerId, username,       │     │  │
│  │  │         nasIp, cprId, inputOctets, outputOctets,                │     │  │
│  │  │         gigawords, sessionStart/End, acctSessionTime }          │     │  │
│  │  │                                                                 │     │  │
│  │  │  2. message.isValid() → validate required fields                │     │  │
│  │  │  3. message.calculateDataUsage() → bytes + gigawords overflow   │     │  │
│  │  │  4. message.calculateSessionDuration() → Duration.between()     │     │  │
│  │  │                                                                 │     │  │
│  │  │  5. RatingEngineService.processAAARecord(message)               │     │  │
│  │  │     └─ (see delegation chain below)                             │     │  │
│  │  │                                                                 │     │  │
│  │  │  6. CCRDataResponse { total_charge, usage_mb, rate_package }    │     │  │
│  │  └────────────────────────────────────────────────────────────────┘     │  │
│  └─────────────────────────────────────────────────────────────────────────┘  │
│                                                                               │
│  ┌─ Path B: Kafka ─────────────────────────────────────────────────────────┐  │
│  │                                                                         │  │
│  │  RADIUS AAA Server → Kafka (ACCT_CDR topic) → AAARecordKafkaConsumer    │  │
│  │       → parse: RadiusCdrRecord → AAARecordMessage                       │  │
│  │       → RatingEngineService.processAAARecord(message)                    │  │
│  │       (same pipeline as gRPC path)                                      │  │
│  └─────────────────────────────────────────────────────────────────────────┘  │
│                                                                               │
│  ┌─ Shared Rating Pipeline (both paths) ──────────────────────────────────┐  │
│  │                                                                         │  │
│  │  RatingEngineService.processAAARecord(AAARecordMessage)                 │  │
│  │    │                                                                    │  │
│  │    ├─ EntityMapper.convertAAARecordMessageToAAARecord()                 │  │
│  │    │   → aaaRecordRepository.save() [PostgreSQL]                        │  │
│  │    │                                                                    │  │
│  │    └─ rateAAARecord(aaaRecord)                                          │  │
│  │        │                                                                │  │
│  │        ├─ custPlanMapppingRepository.findByCprId(cprId)                 │  │
│  │        │   → CustPlanMapping (active plan check)                        │  │
│  │        │                                                                │  │
│  │        ├─ postpaidPlanRepo.findById(planId)                             │  │
│  │        │   → PostpaidPlan { quotatype, packageGroupId, allowOverUsage } │  │
│  │        │                                                                │  │
│  │        ├─ if (!allowOverUsage) → ErrorRatedRecord, return null          │  │
│  │        │                                                                │  │
│  │        ├─ ratePackageGroupMappingRegistry                               │  │
│  │        │   .getRatePackageMappingsByGroupId(packageGroupId)             │  │
│  │        │   → for each RegexRatePackageMapping:                          │  │
│  │        │       if (mapping.matches(aaaRecord)):  ← NAS IP regex         │  │
│  │        │           ratePackage = mapping.getRatePackage()                │  │
│  │        │                                                                │  │
│  │        ├─ calculateCharges(record, ratePackage, postpaidPlan)           │  │
│  │        │   → quotatype == "DATA": bytes → pulses × ratePerPulse         │  │
│  │        │   → quotatype == "TIME": seconds → pulses × ratePerPulse       │  │
│  │        │                                                                │  │
│  │        ├─ EntityMapper.createRateRecord() → RatedRecord                 │  │
│  │        │   → ratedRecordRepository.save() [PostgreSQL]                  │  │
│  │        │                                                                │  │
│  │        ├─ pushRecordToKafka.pushRecordToActiveTopics(ratedRecord)       │  │
│  │        │   → Kafka (all enabled RatedRecordDistribution topics)         │  │
│  │        │                                                                │  │
│  │        └─ aaaRecord.processingStatus = "RATED"                          │  │
│  │                                                                         │  │
│  └─────────────────────────────────────────────────────────────────────────┘  │
│                                                                               │
│  ── Quota Update (admin/cron — separate from rating) ──                       │
│                                                                               │
│  CustQuotaUpdateController → CustomerServiceImpl.updateCustQuotaDetails()     │
│       → usedQuotaKB=0, currentSessionUsageVolume=0, lastQuotaReset=now()     │
│       → Kafka: CustQuotaDetailMessage → CMS sync                             │
│                                                                               │
└───────────────────────────────────────────────────────────────────────────────┘
```

---

## 12. Voice vs Data vs SMS — Comparison Table

| Aspect | Voice | Data | SMS |
|---|---|---|---|
| **Ingestion** | gRPC CCR-Initial/Update/Terminate | gRPC ProcessCCRData (single event) + Kafka AAA | gRPC ProcessCCRSms (one-shot) |
| **Event Model** | Multi-stage call session | Single rating event per AAA record | One-shot per message |
| **Handler** | `CCRInitialRequestHandler` + `CCRUpdateRequestHandler` + `CCRTerminateRequestHandler` | `CCRDataRequestHandler` | `CCRSmsRequestHandler` |
| **Proto RPC** | `ProcessCCRInitial/Update/Terminate` | `ProcessCCRData` | `ProcessCCRSms` |
| **Plan Resolution** | `PlanResolutionService.resolvePlan()` (voiceFlag) | `CustPlanMapping.findByCprId()` → PostpaidPlan | `PlanResolutionService.resolveSmsplan()` (smsFlag) |
| **Entity Chain** | `Customers → CustPlanMapping → Balance` | `CustPlanMapping → PostpaidPlan → RatePackageGroupMappingRegistry` | `Customers → CustPlanMapping → Balance` |
| **Rating Service** | `VoiceRatingEngineService` | `RatingEngineService` (shared by gRPC + Kafka) | `SmsRatingEngineService` |
| **Rate Package Resolution** | Zone-based Trie prefix matching (called number) | Regex/pattern matching (NAS IP) via `RatePackageGroupMappingRegistry` | Zone-based Trie prefix matching |
| **Quota Tracking** | Balance entity (monetary + non-monetary seconds) | CustQuotaDetails (totalQuotaKB, usedQuotaKB) — separate update path | Balance entity (smsNonMonetaryAvailable) |
| **Rating Basis** | Pulses × ratePerPulse (voice seconds) | Pulses × ratePerPulse (bytes for DATA, seconds for TIME) | Per-message rate |
| **Real-time Control** | Yes (granted units, 20% reauth, reservation) | No (rate-on-event, no reservation) | No (one-shot) |
| **Bifurcation** | Yes (NON_MONETARY → MONETARY) | No | Yes (NON_MONETARY → MONETARY) |
| **Overage Handling** | Monetary fallback from wallet | `allowOverUsage` → rate via pulse calculation or skip | Monetary fallback from wallet |
| **Output** | VoiceRatedRecord + WalletUpdate | RatedRecord (via distribution registry) | RatedRecord |
| **Redis Cache** | Sessions, Zone Tries | Rate packages (registry) | SMS cache |

---

---

## Appendix: Key Configuration Constants (DATA)

| Constant | Value | Purpose |
|---|---|---|
| `QUATA_TYPE_DATA` | `"DATA"` | Volume-based quota type identifier |
| `QUATA_TYPE_TIME` | `"TIME"` | Time-based quota type identifier |
| `BYTES_IN_KB` | 1,024 | Bytes per KB |
| `BYTES_IN_MB` | 1,048,576 | Bytes per MB |
| `BYTES_IN_GB` | 1,073,741,824 | Bytes per GB |
| Gigaword multiplier | 4 × GB | RADIUS Acct-Input/Output-Gigawords = 4 GB each |

---

## Appendix: Error Checkpoints

### A. gRPC Handler Checkpoints (CCRDataRequestHandler)

| Checkpoint | Result Code | Action |
|---|---|---|
| Invalid request (missing required fields) | `INTERNAL_ERROR` | Return error CCRDataResponse |
| Internal/transaction error | `INTERNAL_ERROR` | Return error CCRDataResponse |

### B. Rating Pipeline Checkpoints (shared by gRPC + Kafka paths)

These checkpoints are created by `RatingEngineService.rateAAARecord()` when rating fails at any stage:

| Checkpoint | Reason | Action |
|---|---|---|
| `PLAN_MAPPING_MISSING` | No CustPlanMapping found for cprId | Create ErrorRatedRecord |
| `POSTPAID_PLAN_NOT_FOUND` | PostpaidPlan not found for planId | Create ErrorRatedRecord |
| `ALLOW_OVER_USAGE_DISABLED` | Plan doesn't allow overage charges | Create ErrorRatedRecord, charge = 0 |
| `RATE_PACKAGE_MAPPING_NOT_FOUND` | No regex mappings for packageGroupId | Create ErrorRatedRecord |
| `RATE_PACKAGE_NOT_AVAILABLE` | No regex match or package deleted | Create ErrorRatedRecord |
| `CONFIGURATION_CHECK_ERROR` | General rating calculation failure | Create ErrorRatedRecord |