package com.telco_ocs.OCS.grpc.handlers;

import com.telco_ocs.OCS.balanceService.config.PartitionedExecutorService;
import com.telco_ocs.OCS.ratingengine.enging.SmsRatingEngineService;
import com.telco_ocs.OCS.ratingengine.utils.PlanResolutionService;
import com.telco_ocs.OCS.services.CustomerValidationService;
import com.telco_ocs.OCS.sessionManager.services.SessionStatisticsService;
import com.telecom.ocs.grpc.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class CCRSmsRequestHandler implements CCRRequestHandler<CCRSmsRequest, CCASmsResponse> {

    private final SmsRatingEngineService smsRatingEngineService;
    private final PlanResolutionService planResolutionService;
    private final CustomerValidationService customerValidationService;
    private final SessionStatisticsService statisticsService;
    private final PartitionedExecutorService partitionedExecutor;

    @Override
    public CCASmsResponse handle(CCRSmsRequest request) {
        log.info("[CCR-SMS] Processing: session={}, subscriber={}, called={}, msgCount={}",
                request.getSessionId(), request.getSubscriberId(),
                request.getCalledNumber(), request.getMessageCount());

        String customerId = customerValidationService.resolveCustomerId(request.getSubscriberId());
        if (customerId == null) {
            log.error("[CCR-SMS] Invalid subscriber: {}", request.getSubscriberId());
            statisticsService.recordSubscriberNotFound();
            return buildErrorResponse(request.getSessionId(), ResultCode.SUBSCRIBER_NOT_FOUND, "Subscriber not found");
        }

        try {
            return partitionedExecutor.submitAndWait(customerId,
                    () -> processSmsinTransaction(request, customerId));
        } catch (Exception e) {
            log.error("[CCR-SMS] ERROR: {}", e.getMessage(), e);
            statisticsService.recordInternalError();
            return buildErrorResponse(request.getSessionId(), ResultCode.INTERNAL_ERROR, e.getMessage());
        }
    }

    private CCASmsResponse processSmsinTransaction(CCRSmsRequest request, String customerId) {
        PlanResolutionService.PlanResolutionResult planResult =
                planResolutionService.resolveSmsplan(customerId, request.getMsisdn());

        if (planResult == null) {
            log.error("[CCR-SMS] No SMS plan found for subscriber: {}", request.getSubscriberId());
            return buildErrorResponse(request.getSessionId(), ResultCode.PLAN_NOT_FOUND, "SMS plan not found");
        }

        int messageCount = request.getMessageCount() > 0 ? request.getMessageCount() : 1;

        SmsRatingEngineService.SmsRatingResult result = smsRatingEngineService.rateSms(
                customerId,
                request.getMsisdn(),
                request.getSessionId(),
                request.getCalledNumber(),
                messageCount,
                planResult
        );

        if (!result.success) {
            log.error("[CCR-SMS] Rating failed: subscriber={}, reason={}", request.getSubscriberId(), result.errorMessage);
            return buildErrorResponse(request.getSessionId(), ResultCode.INSUFFICIENT_BALANCE, result.errorMessage);
        }

        log.info("[CCR-SMS] SUCCESS: session={}, charge={}, balanceType={}, remaining={}",
                request.getSessionId(), result.totalCharge, result.balanceType, result.remainingBalance);

        return CCASmsResponse.newBuilder()
                .setResultCode(ResultCode.SUCCESS)
                .setSessionId(request.getSessionId())
                .setGrantedUnits(result.grantedUnits)
                .setBalanceTypeUsed("MONETARY".equals(result.balanceType != null ? result.balanceType.name() : "")
                        ? BalanceType.MONETARY : BalanceType.NON_MONETARY)
                .setRemainingBalance(result.remainingBalance.doubleValue())
                .setTotalCharge(result.totalCharge.doubleValue())
                .setMessage("Success")
                .build();
    }

    private CCASmsResponse buildErrorResponse(String sessionId, ResultCode resultCode, String message) {
        return CCASmsResponse.newBuilder()
                .setResultCode(resultCode)
                .setSessionId(sessionId)
                .setGrantedUnits(0)
                .setBalanceTypeUsed(BalanceType.MONETARY)
                .setRemainingBalance(0.0)
                .setTotalCharge(0.0)
                .setMessage(message)
                .build();
    }
}
