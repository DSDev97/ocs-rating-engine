package com.telco_ocs.OCS.grpc.handlers;

import com.telco_ocs.OCS.balanceService.config.PartitionedExecutorService;
import com.telco_ocs.OCS.balanceService.constants.BalanceType;
import com.telco_ocs.OCS.balanceService.dto.BalanceDTO;
import com.telco_ocs.OCS.balanceService.service.BalanceService;
import com.telco_ocs.OCS.balanceService.service.ReservationService;
import com.telco_ocs.OCS.ratingengine.enging.VoiceRatingEngineService;
import com.telco_ocs.OCS.ratingengine.model.RatePackageGroupMapping;
import com.telco_ocs.OCS.ratingengine.utils.RegistryUtils;
import com.telco_ocs.OCS.sessionManager.services.SessionManager;
import com.telco_ocs.OCS.sessionManager.services.SessionStatisticsService;
import com.telco_ocs.OCS.sessionManager.services.SessionTrackingService;
import com.telco_ocs.OCS.ratingengine.utils.PlanResolutionService;
import com.telco_ocs.OCS.services.CustomerValidationService;
import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.enums.ServiceType;
import com.telecom.ocs.grpc.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
@Slf4j
public class CCRInitialRequestHandler implements CCRRequestHandler<CCRInitialRequest, CCAInitialResponse> {

    private final BalanceService balanceService;
    private final ReservationService reservationService;
    private final SessionManager sessionManager;
    private final PlanResolutionService planResolutionService;
    private final VoiceRatingEngineService voiceRatingEngineService;
    private final CustomerValidationService customerValidationService;
    private final SessionStatisticsService statisticsService;
    private final SessionTrackingService trackingService;
    private final PartitionedExecutorService partitionedExecutor;
    
    @Value("${min.granted.units:600}")
    private int MIN_GRANTED_UNITS;

    @Value("${max.granted.units:3600}")
    private int MAX_GRANTED_UNITS;

    @Override
    public CCAInitialResponse handle(CCRInitialRequest request) {
        statisticsService.recordInitialRequest();
        log.info("[CCR-INITIAL] Processing: session={}, subscriber={}, called={}", 
                request.getSessionId(), request.getSubscriberId(), request.getCalledNumber());

        try {
            String customerId = customerValidationService.resolveCustomerId(request.getSubscriberId());
            if (customerId == null) {
                log.error("[CCR-INITIAL] Invalid subscriber: {}", request.getSubscriberId());
                statisticsService.recordSubscriberNotFound();
                statisticsService.recordInitialFailure();
                return buildErrorResponse(request.getSessionId(), ResultCode.SUBSCRIBER_NOT_FOUND);
            }

            return partitionedExecutor.submitAndWait(customerId,
                    () -> processRequestInTransaction(request, customerId));

        } catch (Exception e) {
            log.error("[CCR-INITIAL] ERROR: {}", e.getMessage(), e);
            statisticsService.recordInternalError();
            statisticsService.recordInitialFailure();
            return buildErrorResponse(request.getSessionId(), ResultCode.INTERNAL_ERROR);
        }
    }

    private CCAInitialResponse processRequestInTransaction(CCRInitialRequest request, String customerId) {
        try {
            ServiceType serviceType = request.getServiceType() == com.telecom.ocs.grpc.ServiceType.VOICE
                    ? ServiceType.VOICE : ServiceType.TIME;

            PlanResolutionService.PlanResolutionResult planResult =
                    planResolutionService.resolvePlan(customerId, request, serviceType);

            if (planResult == null) {
                throw new RuntimeException("No plan found for subscriber: " + request.getSubscriberId());
            }

            balanceService.syncBalanceFromPlan(customerId, request.getCalledNumber(), planResult);
            BalanceDTO balance = balanceService.getBalance(customerId, String.valueOf(planResult.getPlan().getId()));

            if (balance.getAvailableBalance().compareTo(BigDecimal.ZERO) <= 0) {
                throw new RuntimeException("Insufficient balance for subscriber: " + request.getSubscriberId());
            }

            PackageType packageType = PackageType.MONETARY.name().equalsIgnoreCase(balance.getBalanceType())
                    ? PackageType.MONETARY : PackageType.NON_MONETARY;

            Integer grantedUnits = calculateGrantedUnits(balance);
            BigDecimal ratePerMinute = BigDecimal.ZERO;
            BigDecimal reserveAmount;

            if (packageType == PackageType.NON_MONETARY) {
                // RESERVATION: Apply pulse rounding from NON_MONETARY mapping
                if(planResult.getNonMonetaryRatePackageGroupMapping() != null) {
                    RatePackageGroupMapping nonMonetaryMapping = planResult.getNonMonetaryRatePackageGroupMapping();

                    // Calculate reserve amount with pulse rounding
                    reserveAmount = RegistryUtils.calculateNonMonetaryReservation(
                            grantedUnits,
                            nonMonetaryMapping.getPulseValue(),
                            nonMonetaryMapping.getPulseUnit(),
                            nonMonetaryMapping.getRoundingMode());

                    log.info("[CCR-INITIAL] NON_MONETARY: granted={}s, pulse={}s, rounding={}, reserved={}s",
                            grantedUnits, nonMonetaryMapping.getPulseValue(),
                            nonMonetaryMapping.getRoundingMode(), reserveAmount);
                }else{
                    reserveAmount = RegistryUtils.calculateReserveAmount(grantedUnits, PackageType.NON_MONETARY, null, false);
                }
            } else {
                // MONETARY: Use rate package (existing logic - NO CHANGES)
                ratePerMinute = voiceRatingEngineService.getRatePerMinute(
                        planResult.getRatePackage().getId(),
                        planResult.getPackageGroupId(),
                        request.getCalledNumber());

                reserveAmount = RegistryUtils.calculateReserveAmount(grantedUnits, packageType, ratePerMinute, planResult.getNonMonetaryRatePackageGroupMapping() != null? true: false);

                log.info("[CCR-INITIAL] MONETARY: granted={}s, rate={}/min, reserved={}",
                        grantedUnits, ratePerMinute, reserveAmount);
            }

            balanceService.reserveBalance(customerId, String.valueOf(planResult.getPlan().getId()), reserveAmount,
                    packageType == PackageType.MONETARY ? BalanceType.MONETARY : BalanceType.NON_MONETARY);

            reservationService.createReservation(request.getSessionId(), customerId,
                    reserveAmount, grantedUnits, packageType);

            sessionManager.createSessionWithContext(request.getSessionId(), customerId,
                    request.getMsisdn(), request.getCalledNumber(), planResult.getZone(),
                    serviceType, packageType, grantedUnits, reserveAmount, ratePerMinute, planResult);

            trackingService.recordEvent(request.getSessionId(), "INITIAL", grantedUnits, 0,
                    reserveAmount, BigDecimal.ZERO, null, null, "Session initiated successfully");

            statisticsService.recordInitialSuccess();
            log.info("[CCR-INITIAL] SUCCESS: session={}, granted={}s, reserved={}", 
                    request.getSessionId(), grantedUnits, reserveAmount);

            return buildSuccessResponse(request.getSessionId(), grantedUnits, balance);

        } catch (Exception e) {
            log.error("[CCR-INITIAL] Transaction failed: {}", e.getMessage(), e);
            statisticsService.recordInternalError();
            statisticsService.recordInitialFailure();
            throw e;
        }
    }

    private int calculateGrantedUnits(BalanceDTO balance) {
        return RegistryUtils.calculateVoiceSliceGrantedUnits(
                balance.getAvailableBalance(),
                PackageType.valueOf(balance.getBalanceType()),
                balance.getAvailableBalance(),
                MIN_GRANTED_UNITS,
                MAX_GRANTED_UNITS
        );
    }

    private CCAInitialResponse buildSuccessResponse(String sessionId, int grantedUnits, BalanceDTO balance) {
        return CCAInitialResponse.newBuilder()
                .setResultCode(ResultCode.SUCCESS)
                .setSessionId(sessionId)
                .setGrantedUnits(grantedUnits)
                .setValidityTime(3600)
                .setBalanceTypeUsed("MONETARY".equals(balance.getBalanceType()) ? com.telecom.ocs.grpc.BalanceType.MONETARY : com.telecom.ocs.grpc.BalanceType.NON_MONETARY)
                .setRemainingBalance(balance.getAvailableBalance().doubleValue())
                .setMessage("Success")
                .build();
    }

    private CCAInitialResponse buildErrorResponse(String sessionId, ResultCode resultCode) {
        return CCAInitialResponse.newBuilder()
                .setResultCode(resultCode)
                .setSessionId(sessionId)
                .setGrantedUnits(0)
                .setValidityTime(0)
                .setBalanceTypeUsed(com.telecom.ocs.grpc.BalanceType.MONETARY)
                .setRemainingBalance(0.0)
                .setMessage(resultCode.name())
                .build();
    }
}
