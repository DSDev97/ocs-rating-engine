package com.telco_ocs.OCS.ratingengine.enging;

import com.telco_ocs.OCS.dto.RatedRecordDTO;
import com.telco_ocs.OCS.entity.PostpaidPlan;
import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.enums.ServiceType;
import com.telco_ocs.OCS.kafka.RatedRecordKafkaProducer;
import com.telco_ocs.OCS.ratingengine.utils.UnitConverter;
import com.telco_ocs.OCS.repository.PostpaidPlanRepository;
import com.telco_ocs.OCS.sessionManager.model.CallSession;
import com.telco_ocs.OCS.sessionManager.services.CacheService;
import com.telco_ocs.OCS.ratingengine.model.*;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageGroupMappingRepo;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageRepo;
import com.telco_ocs.OCS.ratingengine.repos.RatedRecordRepository;
import com.telco_ocs.OCS.ratingengine.repos.ZoneRepository;
import com.telco_ocs.OCS.ratingengine.services.ZoneLookupService;
import lombok.*;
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
public class VoiceRatingEngineService {

    private final ZoneLookupService zoneLookupService;
    private final RatePackageRepo ratePackageRepo;
    private final CacheService cacheService;
    private final ZoneRepository zoneRepository;
    private final RatePackageGroupMappingRepo packageGroupMappingRepo;
    private final RatedRecordRepository ratedRecordRepository;
    private final PostpaidPlanRepository postpaidPlanRepository;
    private final RatedRecordKafkaProducer ratedRecordKafkaProducer;

    public BigDecimal getRatePerMinute(Long ratePackageId, Long packageGroupId, String calledNumber) {
        RatePackage ratePackage = cacheService.getRatePackage(ratePackageId).orElse(null);
        if (ratePackage == null) {
            String zone = zoneLookupService.getZoneForNumber(packageGroupId, calledNumber);
            if (zone == null) {
                return BigDecimal.ZERO;
            }
            Zone zoneEntity = zoneRepository.findByZoneName(zone).orElse(null);
            if (zoneEntity == null) {
                return BigDecimal.ZERO;
            }
            RatePackageGroupMapping mapping = packageGroupMappingRepo.findByGroupIdAndZoneMappingId(packageGroupId, zoneEntity.getZoneId());
            if (mapping == null) {
                return BigDecimal.ZERO;
            }
            ratePackage = ratePackageRepo.findById(mapping.getRatePackageId()).orElse(null);
            if (ratePackage == null) {
                return BigDecimal.ZERO;
            }
            cacheService.putRatePackage(ratePackageId, ratePackage);
        }
        return calculateRatePerMinute(ratePackage);
    }

    public RatingContext calculateRate(Long ratePackageId, Long packageGroupId, String calledNumber, int durationSeconds) {
        RatePackage ratePackage = cacheService.getRatePackage(ratePackageId).orElse(null);
        String zone = null;
        if (ratePackage == null) {
            zone = zoneLookupService.getZoneForNumber(packageGroupId, calledNumber);
            if (zone == null) {
                log.warn("No zone found for number: {}", calledNumber);
                return RatingContext.builder()
                        .totalCharge(BigDecimal.ZERO)
                        .ratePerMinute(BigDecimal.ZERO)
                        .zoneName(null)
                        .ratePackageId(null)
                        .packageGroupId(packageGroupId)
                        .build();
            }
            String finalZone = zone;
            Zone zoneEntity = zoneRepository.findByZoneName(zone).orElseThrow(() -> new RuntimeException("Zone not found: " + finalZone));

            RatePackageGroupMapping ratePackageGroupMapping = packageGroupMappingRepo.findByGroupIdAndZoneMappingId(packageGroupId, zoneEntity.getZoneId());
            if (ratePackageGroupMapping == null) {
                throw new RuntimeException("Rate package group mapping is not found based on ratePackageGroupId: " + packageGroupId + " and zoneId: " + zoneEntity.getZoneId() + " !");
            }

            ratePackage = ratePackageRepo.findById(ratePackageGroupMapping.getRatePackageId()).orElse(null);
            if (ratePackage == null) {
                log.warn("No rate package found for group: {}", packageGroupId);
                return RatingContext.builder()
                        .totalCharge(BigDecimal.ZERO)
                        .ratePerMinute(BigDecimal.ZERO)
                        .zoneName(zone)
                        .ratePackageId(null)
                        .packageGroupId(packageGroupId)
                        .build();
            }
            cacheService.putRatePackage(ratePackageId, ratePackage);
        }

        PulseManagement pulse = ratePackage.getPulse();
        if (pulse == null) {
            log.warn("No pulse configured for rate package: {}", packageGroupId);
            return RatingContext.builder()
                    .totalCharge(BigDecimal.ZERO)
                    .ratePerMinute(BigDecimal.ZERO)
                    .zoneName(zone)
                    .ratePackageId(ratePackage.getId())
                    .packageGroupId(packageGroupId)
                    .build();
        }

        BigDecimal durationInPulseUnit = UnitConverter.convertSecondsToTimeUnit(BigDecimal.valueOf(durationSeconds), pulse.getPulseUnit());
        int pulsesConsumed = Math.toIntExact(UnitConverter.calculateTimePulses(durationInPulseUnit, BigDecimal.valueOf(pulse.getPulseValue()), ratePackage.getRoundingMode()));
        BigDecimal totalCharge = BigDecimal.valueOf(pulsesConsumed).multiply(BigDecimal.valueOf(ratePackage.getRatePerPulse()));
        BigDecimal ratePerMinute = calculateRatePerMinute(ratePackage);

        log.debug("Rating: zone={}, duration={}s, pulses={}, rate={}, charge={}, ratePerMin={}",
                zone, durationSeconds, pulsesConsumed, ratePackage.getRatePerPulse(), totalCharge, ratePerMinute);

        return RatingContext.builder()
                .totalCharge(totalCharge)
                .zoneName(zone)
                .ratePackageId(ratePackage.getId())
                .packageGroupId(packageGroupId)
                .ratePerMinute(ratePerMinute)
                .ratedUnits(pulsesConsumed)
                .build();
    }

    private BigDecimal calculateRatePerMinute(RatePackage ratePackage) {
        if (ratePackage == null || ratePackage.getPulse() == null) {
            return BigDecimal.ZERO;
        }

        PulseManagement pulse = ratePackage.getPulse();
        BigDecimal ratePerPulse = BigDecimal.valueOf(ratePackage.getRatePerPulse());
        BigDecimal pulseValue = BigDecimal.valueOf(pulse.getPulseValue());

        String unit = pulse.getPulseUnit().toUpperCase();

        if ("HOURS".equalsIgnoreCase(unit) || "HOUR".equalsIgnoreCase(unit) || "HR".equalsIgnoreCase(unit)) {
            // ratePerPulse / pulseValue = cost per HOUR → divide by 60 to get cost per MINUTE
            BigDecimal ratePerHour = ratePerPulse.divide(pulseValue, 6, RoundingMode.HALF_UP);
            return ratePerHour.divide(BigDecimal.valueOf(60), 4, RoundingMode.HALF_UP);

        } else if ("MINUTES".equalsIgnoreCase(unit) || "MINUTE".equalsIgnoreCase(unit) || "MIN".equalsIgnoreCase(unit)) {
            // ratePerPulse / pulseValue = cost per MINUTE
            return ratePerPulse.divide(pulseValue, 4, RoundingMode.HALF_UP);

        } else if ("SECONDS".equalsIgnoreCase(unit) || "SECOND".equalsIgnoreCase(unit) || "SEC".equalsIgnoreCase(unit)) {
            // ratePerPulse / pulseValue = cost per SECOND → multiply by 60 to get cost per MINUTE
            BigDecimal ratePerSecond = ratePerPulse.divide(pulseValue, 6, RoundingMode.HALF_UP);
            return ratePerSecond.multiply(BigDecimal.valueOf(60)).setScale(4, RoundingMode.HALF_UP);
        }

        return BigDecimal.ZERO;
    }

    @Transactional(
            isolation = Isolation.READ_COMMITTED,
            propagation = Propagation.REQUIRED,
            rollbackFor = Exception.class,
            timeout = 30
    )
    public void createVoiceRatedRecord(CallSession session, int totalUsedSeconds, BigDecimal totalCharge, RatingContext ratingContext) {
        try {
            RatedRecord ratedRecord = new RatedRecord();
            ratedRecord.setSessionId(session.getSessionId());
            ratedRecord.setCustomerId(Integer.valueOf(session.getCustomerId()));
            ratedRecord.setUsername(session.getMsisdn());
            ratedRecord.setSessionStartTime(session.getStartTime());
            ratedRecord.setSessionEndTime(session.getEndTime() != null ? session.getEndTime() : LocalDateTime.now());
            ratedRecord.setSessionDurationSeconds((long) totalUsedSeconds);
            ratedRecord.setServiceType(ServiceType.VOICE.getDescription());
            ratedRecord.setOverageUsageTimeInSeconds(String.valueOf(totalUsedSeconds));
            ratedRecord.setRatingStatus("RATED");
            ratedRecord.setRatingDate(LocalDateTime.now());

            int nonMonetarySeconds = session.getNonMonetaryConsumedUnits() != null ? session.getNonMonetaryConsumedUnits() : totalUsedSeconds;
            int monetarySeconds = 0;
            if (session.getIsBifurcatedCall() != null && session.getIsBifurcatedCall()) {
                monetarySeconds = session.getMonetaryConsumedUnits() != null ? session.getMonetaryConsumedUnits() : 0;
                ratedRecord.setIsBifurcatedCall(true);
            } else {
                if (session.getBalanceTypeUsed().name().equalsIgnoreCase(PackageType.MONETARY.name())) monetarySeconds = totalUsedSeconds;
                ratedRecord.setIsBifurcatedCall(false);
            }

            ratedRecord.setNonMonetaryUsedSeconds(nonMonetarySeconds);
            ratedRecord.setMonetaryUsedSeconds(monetarySeconds);
            ratedRecord.setConversionTimestamp(session.getConversionTimestamp());
                
            log.info("[RATED-RECORD] Bifurcated call: session={}, total={}s, free={}s, charged={}s",
                        session.getSessionId(), totalUsedSeconds, nonMonetarySeconds, monetarySeconds);

            if(session.getPackageGroupId() != null) {
                RatePackageGroup ratePackageGroup = cacheService.getRatePackageGroup(session.getPackageGroupId()).orElse(null);
                if (ratePackageGroup != null){
                    ratedRecord.setRatePackageGroupId(ratePackageGroup.getGroupId());
                    ratedRecord.setRatePackageGroupName(ratePackageGroup.getGroupName());
                }
            }

            if(session.getRatePackageId() != null) {
                RatePackage ratePackage = cacheService.getRatePackage(session.getRatePackageId()).orElse(null);
                if (ratePackage != null) {
                    ratedRecord.setRatePackageId(ratePackage.getId());
                    ratedRecord.setRatePackageName(ratePackage.getPackageName());
                    ratedRecord.setRateUnit(ratePackage.getPulse().getPulseUnit());
                    ratedRecord.setRoundingMode(ratePackage.getRoundingMode());
                }
            }

            if (ratingContext != null) {
                if(session.getBalanceTypeUsed().name().equalsIgnoreCase(PackageType.MONETARY.name())){
                    ratedRecord.setTotalCharge(totalCharge);
                    ratedRecord.setOverageCharge(totalCharge);
                    if (ratingContext.getRatePerMinute() != null) ratedRecord.setRatePerUnit(ratingContext.getRatePerMinute());
                    if (ratingContext.getRatedUnits() != null) ratedRecord.setChargeblePulses(String.valueOf(ratingContext.getRatedUnits()));
                }
            }
            
            if (session.getPlanId() != null) {
                PostpaidPlan plan = postpaidPlanRepository.findById(Math.toIntExact(Long.parseLong(session.getPlanId()))).orElse(null);
                if (plan != null) {
                    ratedRecord.setPostpaidPlanId(plan.getId());
                    ratedRecord.setPostpaidPlanName(plan.getName());
                    ratedRecord.setPlanGroup(plan.getPlanGroup());
                    ratedRecord.setPlanType(plan.getPlantype());
                }
            }
            
            // Save to database first
            RatedRecord savedRecord = ratedRecordRepository.save(ratedRecord);
            log.info("Voice rated record created: sessionId={}, planId={}, charge={}, pulses={}, duration={}s", 
                    session.getSessionId(), session.getPlanId(), totalCharge, ratedRecord.getChargeblePulses(), totalUsedSeconds);
            
            // Publish to Kafka after successful save
            try {
                RatedRecordDTO ratedRecordDTO = mapToDTO(savedRecord);
                ratedRecordKafkaProducer.publishRatedRecord(ratedRecordDTO);
                log.info("[RATED-RECORD-KAFKA] Published rated record for session: {}", session.getSessionId());
            } catch (Exception e) {
                // Log error but don't fail the transaction - Kafka publish is async
                log.error("[RATED-RECORD-KAFKA] Failed to publish rated record for session: {}, error: {}", 
                        session.getSessionId(), e.getMessage(), e);
            }
        } catch (Exception e) {
            log.error("Failed to create voice rated record for session: {}", session.getSessionId(), e);
        }
    }

    /**
     * Map RatedRecord entity to RatedRecordDTO for Kafka messaging
     */
    private RatedRecordDTO mapToDTO(RatedRecord record) {
        return RatedRecordDTO.builder()
                .ratedRecordId(record.getRatedRecordId())
                .aaaRecordId(record.getAaaRecordId())
                .sessionId(record.getSessionId())
                .customerId(record.getCustomerId())
                .username(record.getUsername())
                .nasIp(record.getNasIp())
                .totalDataUsageBytes(record.getTotalDataUsageBytes())
                .sessionStartTime(record.getSessionStartTime())
                .sessionEndTime(record.getSessionEndTime())
                .sessionDurationSeconds(record.getSessionDurationSeconds())
                .serviceType(record.getServiceType())
                .postpaidPlanId(record.getPostpaidPlanId())
                .postpaidPlanName(record.getPostpaidPlanName())
                .planGroup(record.getPlanGroup())
                .planType(record.getPlanType())
                .ratePackageId(record.getRatePackageId())
                .ratePackageName(record.getRatePackageName())
                .ratePackageGroupId(record.getRatePackageGroupId())
                .ratePackageGroupName(record.getRatePackageGroupName())
                .ratePerUnit(record.getRatePerUnit())
                .rateUnit(record.getRateUnit())
                .roundingMode(record.getRoundingMode())
                .overageCharge(record.getOverageCharge())
                .totalCharge(record.getTotalCharge())
                .taxAmount(record.getTaxAmount())
                .includedQuotaMB(record.getIncludedQuotaMB())
                .includedQuotaGB(record.getIncludedQuotaGB())
                .usagePercentage(record.getUsagePercentage())
                .ratingStatus(record.getRatingStatus())
                .ratingErrorMessage(record.getRatingErrorMessage())
                .ratingDate(record.getRatingDate())
                .ratedBy(record.getRatedBy())
                .createdDate(record.getCreatedDate())
                .modifiedDate(record.getModifiedDate())
                .overageUsageTimeInSeconds(record.getOverageUsageTimeInSeconds())
                .chargeblePulses(record.getChargeblePulses())
                .reRateRequestId(record.getReRateRequestId())
                .reRateStatus(record.getReRateStatus())
                .nonMonetaryUsedSeconds(record.getNonMonetaryUsedSeconds())
                .monetaryUsedSeconds(record.getMonetaryUsedSeconds())
                .isBifurcatedCall(record.getIsBifurcatedCall())
                .conversionTimestamp(record.getConversionTimestamp())
                .nonMonetarySmsCount(record.getNonMonetarySmsCount())
                .monetarySmsCount(record.getMonetarySmsCount())
                .isRefunded(record.getIsRefunded())
                .refundReason(record.getRefundReason())
                .refundTimestamp(record.getRefundTimestamp())
                .version(record.getVersion())
                .build();
    }
}
