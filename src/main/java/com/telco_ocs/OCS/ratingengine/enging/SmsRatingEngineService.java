package com.telco_ocs.OCS.ratingengine.enging;

import com.telco_ocs.OCS.balanceService.model.Balance;
import com.telco_ocs.OCS.balanceService.service.BalanceService;
import com.telco_ocs.OCS.entity.PostpaidPlan;
import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.ratingengine.enums.ServiceType;
import com.telco_ocs.OCS.ratingengine.model.*;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageGroupMappingRepo;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageRepo;
import com.telco_ocs.OCS.ratingengine.repos.RatedRecordRepository;
import com.telco_ocs.OCS.ratingengine.repos.ZoneRepository;
import com.telco_ocs.OCS.ratingengine.services.ZoneLookupService;
import com.telco_ocs.OCS.ratingengine.utils.PlanResolutionService;
import com.telco_ocs.OCS.sessionManager.services.SmsCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class SmsRatingEngineService {

    private final ZoneLookupService zoneLookupService;
    private final ZoneRepository zoneRepository;
    private final RatePackageRepo ratePackageRepo;
    private final RatePackageGroupMappingRepo packageGroupMappingRepo;
    private final RatedRecordRepository ratedRecordRepository;
    private final BalanceService balanceService;
    private final SmsCacheService cacheService;

    /**
     * Core SMS rating — one-shot:
     * 1. Sync SMS balance from plan
     * 2. Resolve rate package via zone lookup (same as VOICE)
     * 3. Determine balance type: non-monetary first, then monetary (bifurcation)
     * 4. Deduct directly (no reservation)
     * 5. Create rated record
     */
    @Transactional(
            isolation = Isolation.READ_COMMITTED,
            propagation = Propagation.REQUIRED,
            rollbackFor = Exception.class,
            timeout = 30
    )
    public SmsRatingResult rateSms(String subscriberId, String msisdn, String sessionId,
                                   String calledNumber, int messageCount,
                                   PlanResolutionService.PlanResolutionResult planResult) {
        try {
            PostpaidPlan plan = planResult.getPlan();
            String planId = String.valueOf(plan.getId());
            Long packageGroupId = planResult.getPackageGroupId();

            balanceService.syncSmsBalanceFromPlan(subscriberId, msisdn, planResult);

            RatePackage ratePackage = resolveRatePackage(packageGroupId, calledNumber);
            if (ratePackage == null) {
                log.error("[SMS-RATE] No rate package: subscriber={}, calledNumber={}", subscriberId, calledNumber);
                return SmsRatingResult.failure("No rate package found for destination: " + calledNumber);
            }

            BigDecimal ratePerSms = BigDecimal.valueOf(ratePackage.getRatePerPulse()).setScale(4, RoundingMode.HALF_UP);
            Balance balance = balanceService.getBalanceEntity(subscriberId, planId);

            // Bifurcation: non-monetary first, remainder on monetary
            int nonMonetaryCount = 0;
            int monetaryCount = 0;
            BigDecimal totalCharge = BigDecimal.ZERO;

            BigDecimal smsNonMonAvail = balance.getSmsNonMonetaryAvailable();
            if (smsNonMonAvail.compareTo(BigDecimal.valueOf(messageCount)) >= 0) {
                nonMonetaryCount = messageCount;
            } else {
                nonMonetaryCount = smsNonMonAvail.intValue();
                monetaryCount = messageCount - nonMonetaryCount;
                totalCharge = ratePerSms.multiply(BigDecimal.valueOf(monetaryCount));
            }

            if (nonMonetaryCount > 0)
                balanceService.settleSmsBalance(subscriberId, planId,
                        BigDecimal.ZERO, PackageType.NON_MONETARY, nonMonetaryCount);

            if (monetaryCount > 0)
                balanceService.settleSmsBalance(subscriberId, planId,
                        totalCharge, PackageType.MONETARY, monetaryCount);

            PackageType dominantType = monetaryCount > 0 ? PackageType.MONETARY : PackageType.NON_MONETARY;

            createSmsRatedRecord(subscriberId, msisdn, sessionId, messageCount, totalCharge,
                    ratePerSms, nonMonetaryCount, monetaryCount, ratePackage, plan);

            Balance updated = balanceService.getBalanceEntity(subscriberId, planId);
            BigDecimal remaining = dominantType == PackageType.NON_MONETARY
                    ? updated.getSmsNonMonetaryAvailable()
                    : updated.getMonetaryAvailable();

            log.info("[SMS-RATE] SUCCESS: subscriber={}, session={}, msgs={}, nonMon={}, mon={}, charge={}",
                    subscriberId, sessionId, messageCount, nonMonetaryCount, monetaryCount, totalCharge);

            return SmsRatingResult.success(totalCharge, dominantType, remaining, messageCount);

        } catch (Exception e) {
            log.error("[SMS-RATE] FAILED: subscriber={}, session={}, error={}", subscriberId, sessionId, e.getMessage(), e);
            return SmsRatingResult.failure(e.getMessage());
        }
    }

    /**
     * Refund SMS on Diameter delivery failure.
     * Reverses balance deduction and updates rated record with refund flag + negative charge.
     */
    @Transactional(
            isolation = Isolation.READ_COMMITTED,
            propagation = Propagation.REQUIRED,
            rollbackFor = Exception.class,
            timeout = 30
    )
    public void refundSms(String subscriberId, String sessionId, String refundReason,
                          PlanResolutionService.PlanResolutionResult planResult) {
        try {
            String planId = String.valueOf(planResult.getPlan().getId());

            RatedRecord ratedRecord = ratedRecordRepository.findBySessionId(sessionId)
                    .orElseThrow(() -> new RuntimeException("Rated record not found for session: " + sessionId));

            BigDecimal originalCharge = ratedRecord.getTotalCharge() != null
                    ? ratedRecord.getTotalCharge() : BigDecimal.ZERO;

            int nonMonCount = ratedRecord.getNonMonetarySmsCount() != null ? ratedRecord.getNonMonetarySmsCount() : 0;
            int monCount = ratedRecord.getMonetarySmsCount() != null ? ratedRecord.getMonetarySmsCount() : 0;

            if (nonMonCount > 0)
                balanceService.refundSmsBalance(subscriberId, planId, BigDecimal.ZERO, PackageType.NON_MONETARY, nonMonCount);

            if (monCount > 0)
                balanceService.refundSmsBalance(subscriberId, planId, originalCharge, PackageType.MONETARY, monCount);

            ratedRecord.setIsRefunded(true);
            ratedRecord.setRefundReason(refundReason);
            ratedRecord.setRefundTimestamp(LocalDateTime.now());
            ratedRecord.setTotalCharge(originalCharge.negate());
            ratedRecord.setRatingStatus("REFUNDED");
            ratedRecordRepository.save(ratedRecord);

            log.info("[SMS-REFUND] SUCCESS: subscriber={}, session={}, refunded={}, reason={}",
                    subscriberId, sessionId, originalCharge, refundReason);

        } catch (Exception e) {
            log.error("[SMS-REFUND] FAILED: subscriber={}, session={}, error={}", subscriberId, sessionId, e.getMessage(), e);
            throw e;
        }
    }

    private RatePackage resolveRatePackage(Long packageGroupId, String callingNumber) {
        try {
            // Get zone for called number
            String zone = zoneLookupService.getZoneForNumber(packageGroupId, callingNumber);
            if (zone == null) {
                log.warn("[PLAN-RESOLVE] No zone found for calledNumber: {}", callingNumber);
                return null;
            }

            // Get zone entity
            Zone zoneEntity = zoneRepository.findByZoneName(zone).orElse(null);
            if (zoneEntity == null) {
                log.warn("[PLAN-RESOLVE] Zone entity not found: {}", zone);
                return null;
            }

            // Get rate package group mapping
            RatePackageGroupMapping mapping = packageGroupMappingRepo.findByGroupIdAndZoneMappingId(packageGroupId, zoneEntity.getZoneId());
            if (mapping == null) {
                log.warn("[PLAN-RESOLVE] No rate package mapping found for packageGroupId: {}, zoneId: {}",
                        packageGroupId, zoneEntity.getZoneId());
                return null;
            }

            // Get rate package
            RatePackage ratePackage = ratePackageRepo.findById(mapping.getRatePackageId()).orElse(null);
            if (ratePackage == null) {
                log.warn("[PLAN-RESOLVE] Rate package not found: {}", mapping.getRatePackageId());
                return null;
            }

            log.debug("[PLAN-RESOLVE] Resolved rate package: zone={}, ratePackageId={}", zone, ratePackage.getId());

            cacheService.putRatePackage(packageGroupId, ratePackage);
            return ratePackage;

        } catch (Exception e) {
            log.error("[PLAN-RESOLVE] Error resolving rate package: packageGroupId={}, callingNumber={}",
                    packageGroupId, callingNumber, e);
            return null;
        }
    }


    private void createSmsRatedRecord(String subscriberId, String msisdn, String sessionId,
                                      int messageCount, BigDecimal totalCharge, BigDecimal ratePerSms,
                                      int nonMonetaryCount, int monetaryCount,
                                      RatePackage ratePackage, PostpaidPlan plan) {
        RatedRecord record = new RatedRecord();
        record.setSessionId(sessionId);
        record.setCustomerId(Integer.valueOf(subscriberId));
        record.setUsername(msisdn);
        record.setServiceType(ServiceType.SMS.getDescription());
        record.setSessionStartTime(LocalDateTime.now());
        record.setSessionEndTime(LocalDateTime.now());
        record.setRatingStatus("RATED");
        record.setRatingDate(LocalDateTime.now());
        record.setTotalCharge(totalCharge);
        record.setOverageCharge(totalCharge);
        record.setRatePerUnit(ratePerSms);
        record.setChargeblePulses(String.valueOf(messageCount));
        record.setNonMonetarySmsCount(nonMonetaryCount);
        record.setMonetarySmsCount(monetaryCount);
        record.setIsRefunded(false);
        record.setIsBifurcatedCall(nonMonetaryCount > 0 && monetaryCount > 0);
        record.setPostpaidPlanId(plan.getId());
        record.setPostpaidPlanName(plan.getName());
        record.setPlanGroup(plan.getPlanGroup());
        record.setPlanType(plan.getPlantype());
        record.setRatePackageId(ratePackage.getId());
        record.setRatePackageName(ratePackage.getPackageName());
        record.setRateUnit(ratePackage.getPulse().getPulseUnit());
        record.setRoundingMode(ratePackage.getRoundingMode());
        ratedRecordRepository.save(record);
        log.info("[SMS-RECORD] Created: session={}, msgs={}, nonMon={}, mon={}, charge={}",
                sessionId, messageCount, nonMonetaryCount, monetaryCount, totalCharge);
    }

    public static class SmsRatingResult {
        public final boolean success;
        public final BigDecimal totalCharge;
        public final PackageType balanceType;
        public final BigDecimal remainingBalance;
        public final int grantedUnits;
        public final String errorMessage;

        private SmsRatingResult(boolean success, BigDecimal totalCharge, PackageType balanceType,
                                BigDecimal remainingBalance, int grantedUnits, String errorMessage) {
            this.success = success;
            this.totalCharge = totalCharge;
            this.balanceType = balanceType;
            this.remainingBalance = remainingBalance;
            this.grantedUnits = grantedUnits;
            this.errorMessage = errorMessage;
        }

        public static SmsRatingResult success(BigDecimal charge, PackageType type,
                                              BigDecimal remaining, int granted) {
            return new SmsRatingResult(true, charge, type, remaining, granted, null);
        }

        public static SmsRatingResult failure(String error) {
            return new SmsRatingResult(false, BigDecimal.ZERO, null, BigDecimal.ZERO, 0, error);
        }
    }
}
