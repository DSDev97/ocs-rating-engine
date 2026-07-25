package com.telco_ocs.OCS.grpc.handlers;

import com.telco_ocs.OCS.balanceService.config.PartitionedExecutorService;
import com.telco_ocs.OCS.balanceService.dto.BalanceDTO;
import com.telco_ocs.OCS.balanceService.service.BalanceService;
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
public class CCRSmsRefundRequestHandler implements CCRRequestHandler<CCRSmsRefundRequest, CCASmsRefundResponse> {

    private final SmsRatingEngineService smsRatingEngineService;
    private final PlanResolutionService planResolutionService;
    private final BalanceService balanceService;
    private final CustomerValidationService customerValidationService;
    private final SessionStatisticsService statisticsService;
    private final PartitionedExecutorService partitionedExecutor;

    @Override
    public CCASmsRefundResponse handle(CCRSmsRefundRequest request) {
        log.info("[CCR-SMS-REFUND] Processing: session={}, subscriber={}, msgCount={}, reason={}",
                request.getSessionId(), request.getSubscriberId(),
                request.getMessageCount(), request.getRefundReason());

        String customerId = customerValidationService.resolveCustomerId(request.getSubscriberId());
        if (customerId == null) {
            log.error("[CCR-SMS-REFUND] Invalid subscriber: {}", request.getSubscriberId());
            statisticsService.recordSubscriberNotFound();
            return buildErrorResponse(request.getSessionId(), ResultCode.SUBSCRIBER_NOT_FOUND, "Subscriber not found");
        }

        try {
            return partitionedExecutor.submitAndWait(customerId,
                    () -> processRefundInTransaction(request, customerId));
        } catch (Exception e) {
            log.error("[CCR-SMS-REFUND] ERROR: {}", e.getMessage(), e);
            statisticsService.recordInternalError();
            return buildErrorResponse(request.getSessionId(), ResultCode.INTERNAL_ERROR, e.getMessage());
        }
    }

    private CCASmsRefundResponse processRefundInTransaction(CCRSmsRefundRequest request, String customerId) {
        PlanResolutionService.PlanResolutionResult planResult =
                planResolutionService.resolveSmsplan(customerId, request.getMsisdn());

        if (planResult == null) {
            log.error("[CCR-SMS-REFUND] No SMS plan found for subscriber: {}", request.getSubscriberId());
            return buildErrorResponse(request.getSessionId(), ResultCode.PLAN_NOT_FOUND, "SMS plan not found");
        }

        smsRatingEngineService.refundSms(
                customerId,
                request.getSessionId(),
                request.getRefundReason(),
                planResult
        );

        String planId = String.valueOf(planResult.getPlan().getId());
        BalanceDTO balance = balanceService.getBalance(customerId, planId);

        log.info("[CCR-SMS-REFUND] SUCCESS: session={}, subscriber={}, remainingBalance={}",
                request.getSessionId(), request.getSubscriberId(), balance.getAvailableBalance());

        return CCASmsRefundResponse.newBuilder()
                .setResultCode(ResultCode.SUCCESS)
                .setSessionId(request.getSessionId())
                .setRemainingBalance(balance.getAvailableBalance().doubleValue())
                .setMessage("Refund processed successfully")
                .build();
    }

    private CCASmsRefundResponse buildErrorResponse(String sessionId, ResultCode resultCode, String message) {
        return CCASmsRefundResponse.newBuilder()
                .setResultCode(resultCode)
                .setSessionId(sessionId)
                .setRefundedAmount(0.0)
                .setRemainingBalance(0.0)
                .setMessage(message)
                .build();
    }
}
