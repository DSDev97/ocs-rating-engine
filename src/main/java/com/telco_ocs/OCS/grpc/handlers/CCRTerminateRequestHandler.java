package com.telco_ocs.OCS.grpc.handlers;

import com.telco_ocs.OCS.balanceService.config.PartitionedExecutorService;
import com.telco_ocs.OCS.balanceService.dto.BalanceDTO;
import com.telco_ocs.OCS.balanceService.service.BalanceService;
import com.telco_ocs.OCS.balanceService.service.BalanceSettlementService;
import com.telco_ocs.OCS.balanceService.service.CustomerWalletService;
import com.telco_ocs.OCS.dto.CustomerWalletUpdateDTO;
import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.ratingengine.enging.VoiceRatingEngineService;
import com.telco_ocs.OCS.balanceService.service.ReservationService;
import com.telco_ocs.OCS.ratingengine.model.RatingContext;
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
public class CCRTerminateRequestHandler implements CCRRequestHandler<CCRTerminateRequest, CCATerminateResponse> {

    private final BalanceService balanceService;
    private final BalanceSettlementService balanceSettlementService;
    private final ReservationService reservationService;
    private final SessionManager sessionManager;
    private final VoiceRatingEngineService voiceRatingEngineService;
    private final CustomerValidationService customerValidationService;
    private final SessionStatisticsService statisticsService;
    private final SessionTrackingService trackingService;
    private final PartitionedExecutorService partitionedExecutor;
    private final CustomerWalletService customerWalletService;

    @Override
    public CCATerminateResponse handle(CCRTerminateRequest request) {
        statisticsService.recordTerminateRequest();
        log.info("[CCR-TERMINATE] Processing: session={}, totalUsed={}s", 
                request.getSessionId(), request.getTotalUsedUnits());

        String customerId = customerValidationService.resolveCustomerId(request.getSubscriberId());
        if (customerId == null) {
            log.error("[CCR-TERMINATE] Invalid subscriber: {}", request.getSubscriberId());
            statisticsService.recordSubscriberNotFound();
            statisticsService.recordTerminateFailure();
            return buildErrorResponse(request.getSessionId(), ResultCode.SUBSCRIBER_NOT_FOUND);
        }

        try {
            return partitionedExecutor.submitAndWait(customerId,
                    () -> processTerminateInTransaction(request, customerId));
        } catch (Exception e) {
            log.error("[CCR-TERMINATE] ERROR: {}", e.getMessage(), e);
            statisticsService.recordInternalError();
            statisticsService.recordTerminateFailure();
            return buildErrorResponse(request.getSessionId(), ResultCode.INTERNAL_ERROR);
        }
    }

    @Transactional
    private CCATerminateResponse processTerminateInTransaction(CCRTerminateRequest request, String customerId) {
        try {
            // Refresh session to get latest state
            CallSession session = sessionManager.refreshSession(request.getSessionId());
            
            if (session.getPackageGroupId() == null) {
                log.error("[CCR-TERMINATE] PackageGroupId is null for session: {}", request.getSessionId());
                statisticsService.recordInternalError();
                statisticsService.recordTerminateFailure();
                throw new RuntimeException("PackageGroupId is null for session: " + request.getSessionId());
            }
            
            // Calculate bifurcated usage
            int totalUsedUnits = request.getTotalUsedUnits();
            int monetaryUnits = totalUsedUnits;
            int nonMonetaryUnits;

            if (session.getIsBifurcatedCall() != null && session.getIsBifurcatedCall() 
                    && session.getNonMonetaryConsumedUnits() != null && session.getNonMonetaryConsumedUnits() > 0) {
                nonMonetaryUnits = session.getNonMonetaryConsumedUnits();
                monetaryUnits = totalUsedUnits - nonMonetaryUnits;
                
                log.info("[CCR-TERMINATE] Bifurcated call detected: session={}, total={}s, nonMonetary={}s, monetary={}s",
                        request.getSessionId(), totalUsedUnits, nonMonetaryUnits, monetaryUnits);
            }
            
            RatingContext ratingContext = null;
            BigDecimal totalCharge = BigDecimal.ZERO;
            if (session.getBalanceTypeUsed().name().equalsIgnoreCase(PackageType.MONETARY.name())) {
                // Calculate rate ONLY on monetary portion
                ratingContext = voiceRatingEngineService.calculateRate(session.getRatePackageId(),
                        session.getPackageGroupId(), session.getCalledNumber(),
                        monetaryUnits);
                totalCharge = ratingContext.getTotalCharge();
                log.info("[CCR-TERMINATE] Rating calculated: packageId={}, monetarySeconds={}, charge={}", 
                        session.getPackageGroupId(), monetaryUnits, totalCharge);
            }

            if (session.getBalanceTypeUsed().name().equalsIgnoreCase(PackageType.MONETARY.name())) {
                reservationService.settleReservation(request.getSessionId(), totalCharge, 0, session.getBalanceTypeUsed());
            } else {
                reservationService.settleReservation(request.getSessionId(), BigDecimal.ZERO, request.getTotalUsedUnits(), session.getBalanceTypeUsed());
            }
            
            // Pass bifurcation info to settlement
            boolean isBifurcated = session.getIsBifurcatedCall() != null && session.getIsBifurcatedCall();
            nonMonetaryUnits = isBifurcated && session.getNonMonetaryConsumedUnits() != null
                    ? session.getNonMonetaryConsumedUnits() : 0;
            
            balanceSettlementService.settleBalance(customerId, session.getPlanId(), totalCharge,
                    request.getTotalUsedUnits(), session.getBalanceTypeUsed(), isBifurcated, nonMonetaryUnits, session);

            // Deduct wallet balance and publish to Kafka
            try {
                CustomerWalletUpdateDTO walletUpdate = customerWalletService.deductWalletBalance(
                        customerId, totalCharge, session);
                log.info("[CCR-TERMINATE] Wallet deduction completed: customer={}, status={}, deducted={}",
                        customerId, walletUpdate.getStatus(), walletUpdate.getDeductedAmount());
            } catch (Exception e) {
                // Log error but don't fail the termination which should be the matter of primary concern.
                log.error("[CCR-TERMINATE] Wallet deduction failed for customer: {}, error: {}",
                        customerId, e.getMessage(), e);
                return buildErrorResponse(customerId, ResultCode.INTERNAL_ERROR, e.getMessage());
            }
            
            sessionManager.terminateSession(request.getSessionId(), request.getTotalUsedUnits(),
                    totalCharge.doubleValue(), ratingContext);

            voiceRatingEngineService.createVoiceRatedRecord(session, request.getTotalUsedUnits(), totalCharge, ratingContext);

            trackingService.recordEvent(request.getSessionId(), "TERMINATE", 0, request.getTotalUsedUnits(), 
                    BigDecimal.ZERO, totalCharge, null, null, "Session terminated successfully");

            BalanceDTO balance = balanceService.getBalance(customerId, session.getPlanId());

            statisticsService.recordTerminateSuccess();
            log.info("[CCR-TERMINATE] SUCCESS: session={}, duration={}s, finalBalance={}", 
                    request.getSessionId(), request.getTotalUsedUnits(), balance.getAvailableBalance());

            return buildSuccessResponse(request.getSessionId(), totalCharge, request.getTotalUsedUnits(), balance);
            
        } catch (Exception e) {
            log.error("[CCR-TERMINATE] Transaction failed: {}", e.getMessage(), e);
            statisticsService.recordInternalError();
            statisticsService.recordTerminateFailure();
            throw e;
        }
    }

    private CCATerminateResponse buildSuccessResponse(String sessionId, BigDecimal chargeAmount, 
                                                      int totalDuration, BalanceDTO balance) {
        return CCATerminateResponse.newBuilder()
                .setResultCode(ResultCode.SUCCESS)
                .setSessionId(sessionId)
                .setTotalCharge(chargeAmount.doubleValue())
                .setTotalDuration(totalDuration)
                .setBalanceTypeUsed("MONETARY".equalsIgnoreCase(balance.getBalanceType()) ? BalanceType.MONETARY : BalanceType.NON_MONETARY)
                .setFinalBalance(balance.getAvailableBalance().doubleValue())
                .setMessage("Success")
                .build();
    }

    private CCATerminateResponse buildErrorResponse(String sessionId, ResultCode resultCode) {
        return CCATerminateResponse.newBuilder()
                .setResultCode(resultCode)
                .setSessionId(sessionId)
                .setTotalCharge(0.0)
                .setTotalDuration(0)
                .setBalanceTypeUsed(BalanceType.MONETARY)
                .setFinalBalance(0.0)
                .setMessage(resultCode.name())
                .build();
    }

    private CCATerminateResponse buildErrorResponse(String sessionId, ResultCode resultCode, String message) {
        return CCATerminateResponse.newBuilder()
                .setResultCode(resultCode)
                .setSessionId(sessionId)
                .setTotalCharge(0.0)
                .setTotalDuration(0)
                .setBalanceTypeUsed(BalanceType.MONETARY)
                .setFinalBalance(0.0)
                .setMessage(resultCode.name().toUpperCase() + " :: " + message)
                .build();
    }
}
