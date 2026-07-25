package com.telco_ocs.OCS.sessionManager.services;

import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.enums.ServiceType;
import com.telco_ocs.OCS.enums.SessionState;
import com.telco_ocs.OCS.ratingengine.enging.VoiceRatingEngineService;
import com.telco_ocs.OCS.ratingengine.model.RatingContext;
import com.telco_ocs.OCS.ratingengine.utils.PlanResolutionService;
import com.telco_ocs.OCS.ratingengine.utils.PulseConfiguration;
import com.telco_ocs.OCS.sessionManager.config.SessionLocker;
import com.telco_ocs.OCS.sessionManager.model.CallSession;
import com.telco_ocs.OCS.sessionManager.repository.CallSessionRepository;
import com.telco_ocs.OCS.utils.APIConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
@Slf4j
public class SessionManager {

    private final CallSessionRepository sessionRepository;
    private final RedisTemplate<String, Object> redisTemplate;
    private final VoiceRatingEngineService voiceRatingEngineService;

    private static final String SESSION_CACHE_PREFIX = "session:";
    private static final long SESSION_CACHE_TTL = 3600; // 1 hour

    @Autowired
    private SessionLocker sessionLocker;

    @Transactional
    public void createSessionWithContext(String sessionId, String subscriberId, String msisdn,
                                         String calledNumber, String zone,
                                         ServiceType serviceType,
                                         PackageType balanceType, Integer grantedUnits,
                                         BigDecimal reservedAmount, BigDecimal ratePerMinute,
                                         PlanResolutionService.PlanResolutionResult planResult) {
        sessionLocker.executeWithLock(sessionId, () -> {
            retryOnStaleObject(() -> {
                CallSession session = CallSession.builder()
                        .sessionId(sessionId)
                        .customerId(subscriberId)
                        .msisdn(msisdn)
                        .calledNumber(calledNumber)
                        .zone(zone)
                        .serviceType(serviceType)
                        .sessionState(SessionState.ACTIVE)
                        .status(CallSession.SessionStatus.ACTIVE)
                        .ratePackageId(planResult != null && planResult.getRatePackage() != null && planResult.getRatePackage().getId() != null ? planResult.getRatePackage().getId() : null)
                        .packageGroupId(planResult != null && planResult.getPackageGroupId() != null ? planResult.getPackageGroupId() : null)
                        .ratePerMinute(ratePerMinute)
                        .balanceTypeUsed(balanceType)
                        .grantedUnits(grantedUnits)
                        .consumedUnits(0)
                        .remainingUnits(grantedUnits)
                        .reservedAmount(reservedAmount != null ? reservedAmount : BigDecimal.ZERO)
                        .reservedUnits(BigDecimal.valueOf(grantedUnits))
                        .consumedAmount(BigDecimal.ZERO)
                        .totalCharge(0.0)
                        .pulseCount(0)
                        .reauthCount(0)
                        .ratingContext(null)
                        .startTime(LocalDateTime.now())
                        .planId(planResult != null && planResult.getPlan() != null ? String.valueOf(planResult.getPlan().getId()) : null)
                        .planName(planResult != null && planResult.getPlan() != null ? planResult.getPlan().getName() : null)
                        .groupId(planResult != null && planResult.getPlan() != null ? String.valueOf(planResult.getPlan().getPackageGroupId()) : null)
                        .build();

                // Store NON_MONETARY pulse config if available
                if (planResult.hasNonMonetaryQuota()) {
                    PulseConfiguration nonMonetaryPulse = planResult.getNonMonetaryPulseConfig();
                    session.setNonMonetaryPulseValue(nonMonetaryPulse.getPulseValue());
                    session.setNonMonetaryPulseUnit(nonMonetaryPulse.getPulseUnit());
                    session.setNonMonetaryRoundingMode(nonMonetaryPulse.getRoundingMode());
                }

                session = sessionRepository.save(session);
                cacheSession(session);

                log.info("Created session: sessionId={}, planId={}, zone={}, ratePerMin={}",
                        sessionId, session.getPlanId(), zone, ratePerMinute);
                return session;
            });
            return null;
        });
    }

    @Transactional
    public CallSession updateRatingContext(String sessionId, RatingContext ratingContext) {
        return sessionLocker.executeWithLock(sessionId, () -> retryOnStaleObject(() -> {
            CallSession session = getSessionFromDb(sessionId);
            session.setRatingContext(ratingContext);
            CallSession updated = sessionRepository.save(session);
            cacheSession(updated);
            log.info("Updated rating context: session={}, timeOfDay={}", sessionId, ratingContext.getTimeOfDay());
            return updated;
        }));
    }

    @Transactional
    public CallSession updateConsumedUnits(String sessionId, int usedUnits) {
        return sessionLocker.executeWithLock(sessionId, () -> retryOnStaleObject(() -> {
            CallSession session = getSessionFromDb(sessionId);
            session.setConsumedUnits(session.getConsumedUnits() + usedUnits);
            CallSession updated = sessionRepository.save(session);
            cacheSession(updated);
            log.info("Updated consumed units: session={}, consumed={}", sessionId, updated.getConsumedUnits());
            return updated;
        }));
    }

    @Transactional
    public CallSession updateGrantedUnits(String sessionId, int additionalGrant) {
        return sessionLocker.executeWithLock(sessionId, () -> retryOnStaleObject(() -> {
            CallSession session = getSessionFromDb(sessionId);
            session.setGrantedUnits(session.getGrantedUnits() + additionalGrant);
            session.setReauthCount(session.getReauthCount() + 1);
            session.setLastReauthAt(LocalDateTime.now());
            CallSession updated = sessionRepository.save(session);
            cacheSession(updated);
            log.info("Updated granted units: session={}, granted={}, reauthCount={}",
                    sessionId, updated.getGrantedUnits(), updated.getReauthCount());
            return updated;
        }));
    }

    @Transactional
    public CallSession updateSessionWithRemaining(String sessionId, int consumedUnits, int remainingUnits) {
        return sessionLocker.executeWithLock(sessionId, () -> retryOnStaleObject(() -> {
            CallSession session = getSessionFromDb(sessionId);
            session.setConsumedUnits(consumedUnits);
            session.setRemainingUnits(remainingUnits);
            CallSession updated = sessionRepository.save(session);
            cacheSession(updated);
            log.info("Updated session: sessionId={}, consumed={}, remaining={}",
                    sessionId, consumedUnits, remainingUnits);
            return updated;
        }));
    }

    @Transactional
    public void updateGrantedAndRemaining(CallSession session, int additionalGrant, BigDecimal reservedAmount, BigDecimal ratePerMinute) {
        sessionLocker.executeWithLock(session.getSessionId(), () -> {
                // Refresh session from DB to get latest version before update
                CallSession freshSession = getSessionFromDb(session.getSessionId());
                freshSession.setBalanceTypeUsed(freshSession.getBalanceTypeUsed());
                freshSession.setGrantedUnits(additionalGrant);
                freshSession.setRemainingUnits(additionalGrant);
                freshSession.setReauthCount(freshSession.getReauthCount() + 1);
                freshSession.setLastReauthAt(LocalDateTime.now());
                freshSession.setRatePerMinute(ratePerMinute);
                if(freshSession.getBalanceTypeUsed().name().equalsIgnoreCase(PackageType.MONETARY.name())) freshSession.setReservedAmount(freshSession.getReservedAmount().add(reservedAmount));
                else freshSession.setReservedUnits(freshSession.getReservedUnits().add(reservedAmount));

                CallSession updated = sessionRepository.save(freshSession);
                cacheSession(updated);
                log.info("Updated granted+remaining: session={}, granted={}, remaining={}, reauthCount={}",
                        session.getSessionId(), updated.getGrantedUnits(), updated.getRemainingUnits(), updated.getReauthCount());
                return updated;
        });
    }

    @Transactional
    public CallSession updateSession(String sessionId, int usedUnits, RatingContext ratingContext,
                                     BigDecimal consumedAmount, BigDecimal reservedAmount) {
        return sessionLocker.executeWithLock(sessionId, () -> retryOnStaleObject(() -> {
            CallSession session = getSessionFromDb(sessionId);
            if (usedUnits > 0) {
                session.setConsumedUnits(usedUnits);
            }
            if (consumedAmount.compareTo(BigDecimal.ZERO) > 0) {
                session.setConsumedAmount(consumedAmount);
            }
            if (reservedAmount.compareTo(BigDecimal.ZERO) > 0) {
                session.setReservedAmount(session.getReservedAmount().add(reservedAmount));
            }
            if (ratingContext != null) {
                session.setTotalCharge(ratingContext.getTotalCharge() != null ? ratingContext.getTotalCharge().doubleValue() : session.getTotalCharge());
                session.setPulseCount(ratingContext.getRatedUnits() != null ? ratingContext.getRatedUnits() : session.getPulseCount());
                session.setRatingContext(ratingContext);
            }
            CallSession updated = sessionRepository.save(session);
            cacheSession(updated);
            log.info("Updated session: sessionId={}, consumedUnits={}, consumedAmount={}, totalCharge={}",
                    sessionId, updated.getConsumedUnits(), updated.getConsumedAmount(), updated.getTotalCharge());
            return updated;
        }));
    }

    @Transactional
    public void terminateSession(String sessionId, int totalUsedUnits,
                                 double totalCharge, RatingContext ratingContext) {
        sessionLocker.executeWithLock(sessionId, () -> {
            retryOnStaleObject(() -> {
                CallSession session = getSessionFromDb(sessionId);
                BigDecimal consumedAmount = BigDecimal.valueOf(totalCharge);
                session.setSessionState(SessionState.TERMINATED);
                session.setStatus(CallSession.SessionStatus.TERMINATED);
                session.setConsumedUnits(totalUsedUnits);
                if(session.getBalanceTypeUsed() != null && ratingContext != null && session.getBalanceTypeUsed().name().equalsIgnoreCase(PackageType.MONETARY.name()))
                {
                    session.setConsumedAmount(consumedAmount);
                    session.setTotalCharge(totalCharge);
                    session.setPulseCount(ratingContext.getRatedUnits());
                }
                session.setEndTime(LocalDateTime.now());
                CallSession updated = sessionRepository.save(session);
                removeCachedSession(sessionId);
                log.info("Terminated session: {}, charge: {}, consumed: {}, duration: {}s",
                        sessionId, totalCharge, consumedAmount, totalUsedUnits);
                return updated;
            });
            return null;
        });
    }

    public Optional<CallSession> getSession(String sessionId) {
        CallSession cached = getCachedSession(sessionId);
        if (cached != null) {
            return Optional.of(cached);
        }
        Optional<CallSession> session = sessionRepository.findBySessionId(sessionId);
        session.ifPresent(this::cacheSession);
        return session;
    }

    private CallSession getSessionFromDb(String sessionId) {
        return sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new RuntimeException("Session not found: " + sessionId));
    }

    public static <T> CallSession retryOnStaleObject(Supplier<T> operation) {
        long maxRetries = APIConstants.MAX_RETRIES_FOR_OPTIMISTIC_DB_TRANSACTION; // Increase retry attempts
        long initialDelay = 100; // Initial delay in milliseconds

        for (int i = 0; i < maxRetries; i++) {
            try {
                return (CallSession) operation.get();
            } catch (org.hibernate.StaleObjectStateException | javax.persistence.OptimisticLockException e) {
                if (i == maxRetries - 1) {
                    log.error("Failed after {} retries due to version conflict", maxRetries);
                    throw new RuntimeException("Balance update failed due to concurrent modification", e);
                }
                log.warn("Version conflict detected, retrying... (attempt {}/{})", i + 1, maxRetries);

                // Exponential backoff
                try {
                    Thread.sleep(initialDelay * (1L << i)); // 100ms, 200ms, 400ms, 800ms, 1600ms
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("Retry interrupted", ie);
                }
            }
        }
        throw new RuntimeException("Unexpected error in retry logic");
    }

    public long getActiveSessionCount() {
        return sessionRepository.countActiveSessions();
    }

    public void cacheSession(CallSession session) {
        try {
            String key = SESSION_CACHE_PREFIX + session.getSessionId();
            redisTemplate.opsForValue().set(key, session, SESSION_CACHE_TTL, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.error("Failed to cache session: {}", session.getSessionId(), e);
        }
    }

    private CallSession getCachedSession(String sessionId) {
        try {
            String key = SESSION_CACHE_PREFIX + sessionId;
            return (CallSession) redisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            log.error("Failed to get cached session: {}", sessionId, e);
            return null;
        }
    }

    private void removeCachedSession(String sessionId) {
        try {
            String key = SESSION_CACHE_PREFIX + sessionId;
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.error("Failed to remove cached session: {}", sessionId, e);
        }
    }

    @Transactional(readOnly = true)
    public CallSession refreshSession(String sessionId) {
        return sessionLocker.executeWithLock(sessionId, () -> {
            CallSession session = getSessionFromDb(sessionId);
            cacheSession(session);
            log.debug("Refreshed session: {}", sessionId);
            return session;
        });
    }

    @Transactional
    public CallSession recordConversion(CallSession finalSession, int nonMonetaryConsumedUnits, BigDecimal ratePerMinute, int grantedUnits) {
        return sessionLocker.executeWithLock(finalSession.getSessionId(), () -> {
            // Update session
            finalSession.setBalanceTypeUsed(PackageType.MONETARY);

            finalSession.setRatePerMinute(ratePerMinute);
            finalSession.setGrantedUnits(grantedUnits);
            finalSession.setReservedUnits(BigDecimal.valueOf(grantedUnits));
            finalSession.setNonMonetaryConsumedUnits(nonMonetaryConsumedUnits);
            finalSession.setMonetaryConsumedUnits(0); // Reset monetary counter at conversion
            finalSession.setConversionTimestamp(LocalDateTime.now());
            finalSession.setIsBifurcatedCall(true);
            CallSession updated = sessionRepository.save(finalSession);
            cacheSession(updated);
            log.info("Recorded conversion: session={}, nonMonetaryUsed={}s, timestamp={}",
                        finalSession.getSessionId(), nonMonetaryConsumedUnits, updated.getConversionTimestamp());
            return updated;
        });
    }

    @Transactional
    public void updateMonetaryConsumption(String sessionId, int additionalMonetaryUnits) {
        sessionLocker.executeWithLock(sessionId, () -> {
            retryOnStaleObject(() -> {
                CallSession session = getSessionFromDb(sessionId);
                if (session.getIsBifurcatedCall() != null && session.getIsBifurcatedCall()) {
                    int currentMonetary = session.getMonetaryConsumedUnits() != null 
                            ? session.getMonetaryConsumedUnits() : 0;
                    session.setMonetaryConsumedUnits(currentMonetary + additionalMonetaryUnits);
                    CallSession updated = sessionRepository.save(session);
                    cacheSession(updated);
                    log.debug("Updated monetary consumption: session={}, monetary={}s", 
                            sessionId, updated.getMonetaryConsumedUnits());
                    return updated;
                }
                return session;
            });
            return null;
        });
    }

}
