package com.telco_ocs.OCS.grpc.handlers;

import com.telco_ocs.OCS.balanceService.config.PartitionedExecutorService;
import com.telco_ocs.OCS.balanceService.constants.BalanceType;
import com.telco_ocs.OCS.balanceService.dto.BalanceDTO;
import com.telco_ocs.OCS.balanceService.model.Balance;
import com.telco_ocs.OCS.balanceService.repository.BalanceRepository;
import com.telco_ocs.OCS.balanceService.service.BalanceService;
import com.telco_ocs.OCS.balanceService.service.ReservationService;
import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.ratingengine.constants.RatingConstants;
import com.telco_ocs.OCS.ratingengine.enging.VoiceRatingEngineService;
import com.telco_ocs.OCS.ratingengine.utils.RegistryUtils;
import com.telco_ocs.OCS.sessionManager.services.CacheService;
import com.telco_ocs.OCS.sessionManager.services.SessionManager;
import com.telco_ocs.OCS.sessionManager.services.SessionStatisticsService;
import com.telco_ocs.OCS.sessionManager.services.SessionTrackingService;
import com.telco_ocs.OCS.services.CustomerValidationService;
import com.telco_ocs.OCS.sessionManager.model.CallSession;
import com.telecom.ocs.grpc.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
@Slf4j
public class CCRUpdateRequestHandler implements CCRRequestHandler<CCRUpdateRequest, CCAUpdateResponse> {

    private final BalanceService balanceService;
    private final ReservationService reservationService;
    private final SessionManager sessionManager;
    private final CustomerValidationService customerValidationService;
    private final SessionStatisticsService statisticsService;
    private final SessionTrackingService trackingService;
    private final BalanceRepository balanceRepository;
    private final CacheService cacheService;
    private final PartitionedExecutorService partitionedExecutor;
    private final VoiceRatingEngineService voiceRatingEngineService;

    @Override
    public CCAUpdateResponse handle(CCRUpdateRequest request) {
        statisticsService.recordUpdateRequest();
        log.info("[CCR-UPDATE] Processing: session={}, totalUsedUnits={}", 
                request.getSessionId(), request.getUsedUnits());

        String customerId = customerValidationService.resolveCustomerId(request.getSubscriberId());
        if (customerId == null) {
            log.error("[CCR-UPDATE] Invalid subscriber: {}", request.getSubscriberId());
            statisticsService.recordSubscriberNotFound();
            statisticsService.recordUpdateFailure();
            return buildErrorResponse(request.getSessionId(), ResultCode.SUBSCRIBER_NOT_FOUND);
        }
        
        try {
            return partitionedExecutor.submitAndWait(customerId,
                    () -> processUpdateInTransaction(request, customerId));
        } catch (Exception e) {
            log.error("[CCR-UPDATE] ERROR: {}", e.getMessage(), e);
            statisticsService.recordInternalError();
            statisticsService.recordUpdateFailure();
            return buildErrorResponse(request.getSessionId(), ResultCode.INTERNAL_ERROR);
        }
    }

    @Transactional
    private CCAUpdateResponse processUpdateInTransaction(CCRUpdateRequest request, String customerId) {
        try {
            CallSession session = sessionManager.refreshSession(request.getSessionId());

            int newRemainingUnits = session.getRemainingUnits() - request.getUsedUnits();
            if (newRemainingUnits < 0) newRemainingUnits = 0;
            
            int newConsumedUnits = session.getConsumedUnits() + request.getUsedUnits();
            double remainingPercentage = (double) newRemainingUnits / session.getGrantedUnits();
            
            log.debug("[CCR-UPDATE] consumed={}, granted={}, remaining={}, percentage={}%%", 
                newConsumedUnits, session.getGrantedUnits(), newRemainingUnits, remainingPercentage * 100);

            session = sessionManager.updateSessionWithRemaining(session.getSessionId(), newConsumedUnits, newRemainingUnits);
            
            // Track monetary consumption for bifurcated calls
            if (session.getIsBifurcatedCall() != null && session.getIsBifurcatedCall() 
                    && session.getBalanceTypeUsed() == PackageType.MONETARY) {
                sessionManager.updateMonetaryConsumption(session.getSessionId(), request.getUsedUnits());
            }
            
            BalanceDTO balance = balanceService.getBalance(customerId, session.getPlanId());

            if (remainingPercentage >= RatingConstants.REAUTH_THRESHOLD) {
                log.debug("[CCR-UPDATE] No reauth needed: remaining={}%%", remainingPercentage * 100);
                trackingService.recordEvent(request.getSessionId(), "UPDATE", 0, newConsumedUnits, 
                        BigDecimal.ZERO, BigDecimal.ZERO, null, null, "Usage update, no reauth needed");
                statisticsService.recordUpdateSuccess();
                return buildSuccessResponse(request.getSessionId(), session.getGrantedUnits(), balance);
            }

            statisticsService.recordReauth();
            log.info("[CCR-UPDATE] REAUTH triggered: session={}, remaining={}%%", 
                    request.getSessionId(), remainingPercentage * 100);

            int voiceSlice = calculateVoiceSlice(balance);
            int additionalGrantedUnits = Math.max(RatingConstants.MIN_GRANTED_UNITS,
                    Math.min(voiceSlice, RatingConstants.MAX_GRANTED_UNITS));

            BigDecimal ratePerMinute = session.getRatePerMinute();
            if ((ratePerMinute == null || ratePerMinute.compareTo(BigDecimal.ZERO) == 0) && session.getBalanceTypeUsed() == PackageType.MONETARY) ratePerMinute = voiceRatingEngineService.getRatePerMinute(session.getRatePackageId(),session.getPackageGroupId(), session.getCalledNumber());

            if (balance.getAvailableBalance().compareTo(BigDecimal.valueOf(additionalGrantedUnits)) < 0) {
                additionalGrantedUnits = balance.getAvailableBalance().intValue();
                log.info("[CCR-UPDATE] Insufficient Balance:{} | subscriber={} | balanceType={} | session={}",
                            additionalGrantedUnits, customerId, balance.getBalanceType(), request.getSessionId());
                statisticsService.recordInsufficientBalance();

                if (PackageType.NON_MONETARY.name().equalsIgnoreCase(balance.getBalanceType())) {
                    // Scenario 1: Non-monetary exhausted, settle it first
                    balanceService.settleOnNonMonetaryBalance(balance.getCustomerId(), session.getPlanId(), newConsumedUnits, session);

                    // Scenario 2: Check if monetary available after settlement
                    Balance updatedBalance = balanceRepository.findByCustomerIdAndPlanId(customerId, session.getPlanId()).orElse(null);
                    if (updatedBalance != null && updatedBalance.getMonetaryAvailable().compareTo(BigDecimal.ZERO) > 0) {
                        log.info("[CCR-UPDATE] Switching to MONETARY balance for subscriber: {}", customerId);
                        // Use atomic update to avoid concurrent modification
                        updatedBalance = balanceService.atomicUpdateForBalanceAndSession(balance.getCustomerId(), session.getPlanId());

                        if (ratePerMinute == null || ratePerMinute.compareTo(BigDecimal.ZERO) == 0) ratePerMinute = voiceRatingEngineService.getRatePerMinute(session.getRatePackageId(),session.getPackageGroupId(), session.getCalledNumber());

                        additionalGrantedUnits = RegistryUtils.calculateVoiceSliceGrantedUnits(
                                updatedBalance.getMonetaryAvailable(),
                                PackageType.valueOf(updatedBalance.getActiveBalanceType()),
                                ratePerMinute,
                                RatingConstants.MIN_GRANTED_UNITS,
                                RatingConstants.MAX_GRANTED_UNITS
                        );

                        // Record conversion point - critical for bifurcated charging
                        session = sessionManager.recordConversion(session, newConsumedUnits, ratePerMinute, additionalGrantedUnits);
                    } else {
                        // Scenario 2b: Monetary insufficient after non-monetary settlement
                        reservationService.settleReservation(request.getSessionId(), BigDecimal.ZERO, newConsumedUnits, session.getBalanceTypeUsed());

                        sessionManager.terminateSession(request.getSessionId(), newConsumedUnits,
                                0L, null);

                        voiceRatingEngineService.createVoiceRatedRecord(session, newConsumedUnits, BigDecimal.valueOf(0L), null);

                        trackingService.recordEvent(request.getSessionId(), "TERMINATE", 0, newConsumedUnits,
                                BigDecimal.ZERO, BigDecimal.valueOf(0L), null, null, "Session terminated successfully");

                        statisticsService.recordTerminateSuccess();
                        log.info("[CCR-TERMINATE] SUCCESS: session={}, duration={}s, finalBalance={}",
                                request.getSessionId(), newConsumedUnits, balance.getAvailableBalance());

                        return CCAUpdateResponse.newBuilder()
                                .setResultCode(ResultCode.CALL_SATTLED)
                                .setSessionId(session.getSessionId())
                                .setValidityTime(3600)
                                .setBalanceTypeUsed(com.telecom.ocs.grpc.BalanceType.NON_MONETARY)
                                .setRemainingBalance(balance.getAvailableBalance().doubleValue())
                                .setMessage("NON-MONETARY CALL SETTLED")
                                .build();
                    }
                } else {
                    // Scenario 3: Monetary exhausted, settle it
                    return handleBalanceExhaustion(session, request, newConsumedUnits, ResultCode.INSUFFICIENT_BALANCE);
                }
            }

            if (session.getBalanceTypeUsed() == null) {
                Balance balanceEntity = balanceRepository.findByCustomerIdAndPlanId(customerId, session.getPlanId()).orElse(null);
                if (balanceEntity == null || balanceEntity.getActiveBalanceType() == null) {
                    throw new RuntimeException("Cannot determine active balance type");
                }
                session.setBalanceTypeUsed(PackageType.valueOf(balanceEntity.getActiveBalanceType()));
            }

//            BigDecimal reserveAmount = RegistryUtils.calculateReserveAmount(
//                    additionalGrantedUnits, session.getBalanceTypeUsed(), ratePerMinute);
//
//            if (reserveAmount == null) reserveAmount = BigDecimal.ZERO;

            BigDecimal reserveAmount;

            Boolean hasNonMonetaryPulseBasedReservationAllowed = hasNonMonetaryReservationAllowed(session.getNonMonetaryPulseValue(), session.getNonMonetaryPulseUnit(), session.getNonMonetaryRoundingMode());

            if (PackageType.NON_MONETARY.name().equalsIgnoreCase(balance.getBalanceType())) {
                // RESERVATION: Apply pulse rounding from NON_MONETARY mapping

                if(hasNonMonetaryPulseBasedReservationAllowed) {
                    reserveAmount = RegistryUtils.calculateNonMonetaryReservation(
                            additionalGrantedUnits,
                            session.getNonMonetaryPulseValue(),
                            session.getNonMonetaryPulseUnit(),
                            session.getNonMonetaryRoundingMode());
                }else{
                    reserveAmount = RegistryUtils.calculateReserveAmount(
                            additionalGrantedUnits, PackageType.NON_MONETARY, ratePerMinute, hasNonMonetaryPulseBasedReservationAllowed);
                }

                log.info("[CCR-UPDATE] NON_MONETARY reauth: granted={}s, pulse={}s, reserved={}s",
                        additionalGrantedUnits, session.getNonMonetaryPulseValue(), reserveAmount);
            } else {
                // MONETARY: existing logic (NO CHANGES)
                if (ratePerMinute == null || ratePerMinute.compareTo(BigDecimal.ZERO) == 0) {
                    ratePerMinute = voiceRatingEngineService.getRatePerMinute(
                            session.getRatePackageId(), session.getPackageGroupId(), session.getCalledNumber());
                }

                reserveAmount = RegistryUtils.calculateReserveAmount(
                        additionalGrantedUnits, PackageType.MONETARY, ratePerMinute, null);

                log.info("[CCR-UPDATE] MONETARY reauth: granted={}s, rate={}/min, reserved={}",
                        additionalGrantedUnits, ratePerMinute, reserveAmount);
            }

            balanceService.reserveBalance(customerId, session.getPlanId(), reserveAmount,
                    session.getBalanceTypeUsed() == PackageType.MONETARY ? BalanceType.MONETARY : BalanceType.NON_MONETARY);

            reservationService.addReservation(session, reserveAmount, additionalGrantedUnits, session.getBalanceTypeUsed());
            sessionManager.updateGrantedAndRemaining(session, additionalGrantedUnits, reserveAmount, ratePerMinute);

            trackingService.recordEvent(session.getSessionId(), "REAUTH", additionalGrantedUnits, newConsumedUnits,
                    reserveAmount, BigDecimal.ZERO, null, null, 
                    "Reauth: voice-slice 100%, granted " + additionalGrantedUnits + "s");

            statisticsService.recordUpdateSuccess();
            log.info("[CCR-UPDATE] SUCCESS: session={}, additionalGranted={}s, voiceSlice={}s, reserved={}", 
                    request.getSessionId(), additionalGrantedUnits, voiceSlice, reserveAmount);

            return buildSuccessResponse(request.getSessionId(), additionalGrantedUnits, balance);
            
        } catch (Exception e) {
            log.error("[CCR-UPDATE] Transaction failed: {}", e.getMessage(), e);
            statisticsService.recordInternalError();
            statisticsService.recordUpdateFailure();
            throw e;
        }
    }

    private int calculateVoiceSlice(BalanceDTO originalBalance) {
        return RegistryUtils.calculateVoiceSliceGrantedUnits(
                originalBalance.getAvailableBalance(),
                PackageType.valueOf(originalBalance.getBalanceType()),
                originalBalance.getAvailableBalance(),
                RatingConstants.MIN_GRANTED_UNITS,
                RatingConstants.MAX_GRANTED_UNITS
        );
    }

    private CCAUpdateResponse handleBalanceExhaustion(CallSession session, CCRUpdateRequest request, int newConsumedUnits, ResultCode resultCode) {
        log.error("[CCR-UPDATE] Balance exhausted for subscriber={}, session={}, balanceType={}", 
                request.getSubscriberId(), request.getSessionId(), session.getBalanceTypeUsed());
        int newRemainingUnits = Math.abs(session.getRemainingUnits()-newConsumedUnits);
        sessionManager.updateSessionWithRemaining(session.getSessionId(), newConsumedUnits, Math.max(newRemainingUnits, 0));
        statisticsService.recordUpdateFailure();
        
        return CCAUpdateResponse.newBuilder()
                .setResultCode(resultCode)
                .setSessionId(request.getSessionId())
                .setGrantedUnits(0)
                .setValidityTime(0)
                .setBalanceTypeUsed(session.getBalanceTypeUsed() == PackageType.MONETARY ?
                        com.telecom.ocs.grpc.BalanceType.MONETARY : com.telecom.ocs.grpc.BalanceType.NON_MONETARY)
                .setRemainingBalance(0.0)
                .setMessage("Insufficient balance - terminate call")
                .build();
    }

    private CCAUpdateResponse buildSuccessResponse(String sessionId, int grantedUnits, BalanceDTO balance) {
        return CCAUpdateResponse.newBuilder()
                .setResultCode(ResultCode.SUCCESS)
                .setSessionId(sessionId)
                .setGrantedUnits(grantedUnits)
                .setValidityTime(3600)
                .setBalanceTypeUsed("MONETARY".equals(balance.getBalanceType()) ? com.telecom.ocs.grpc.BalanceType.MONETARY : com.telecom.ocs.grpc.BalanceType.NON_MONETARY)
                .setRemainingBalance(balance.getAvailableBalance().doubleValue())
                .setMessage("Success")
                .build();
    }

    private CCAUpdateResponse buildErrorResponse(String sessionId, ResultCode resultCode) {
        return CCAUpdateResponse.newBuilder()
                .setResultCode(resultCode)
                .setSessionId(sessionId)
                .setGrantedUnits(0)
                .setValidityTime(0)
                .setBalanceTypeUsed(com.telecom.ocs.grpc.BalanceType.MONETARY)
                .setRemainingBalance(0.0)
                .setMessage(resultCode.name())
                .build();
    }

    private Boolean hasNonMonetaryReservationAllowed(Integer pulseValue, String pulseUnit, String roundingMode){
        return pulseValue != null && pulseValue > 0 && pulseUnit != null && !pulseUnit.isEmpty() && roundingMode != null && !roundingMode.isEmpty();
    }
}
