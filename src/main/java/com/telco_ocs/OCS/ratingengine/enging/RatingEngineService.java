package com.telco_ocs.OCS.ratingengine.enging;

import com.telco_ocs.OCS.entity.CustPlanMappping;
import com.telco_ocs.OCS.entity.PostpaidPlan;
import com.telco_ocs.OCS.ratingengine.constants.CheckpointConstants;
import com.telco_ocs.OCS.ratingengine.constants.RatingConstants;
import com.telco_ocs.OCS.ratingengine.dto.AAARecordMessage;
import com.telco_ocs.OCS.ratingengine.model.*;
import com.telco_ocs.OCS.ratingengine.registry.RatePackageGroupMappingRegistry;
import com.telco_ocs.OCS.ratingengine.registry.RatePackageRegistry;
import com.telco_ocs.OCS.ratingengine.repos.AAARecordRepository;
import com.telco_ocs.OCS.ratingengine.repos.ErrorRatedRecordRepository;
import com.telco_ocs.OCS.ratingengine.repos.RatedRecordRepository;
import com.telco_ocs.OCS.ratingengine.utils.*;
import com.telco_ocs.OCS.repository.CustPlanMappingRepository;
import com.telco_ocs.OCS.repository.PostpaidPlanRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
@Slf4j
public class RatingEngineService {

    @Autowired
    private AAARecordRepository aaaRecordRepository;

    @Autowired
    private RatedRecordRepository ratedRecordRepository;

    @Autowired
    private RatePackageRegistry ratePackageRegistry;

    @Autowired
    private RatePackageGroupMappingRegistry ratePackageGroupMappingRegistry;

    @Autowired
    private CustPlanMappingRepository custPlanMapppingRepository;

    @Autowired
    private PostpaidPlanRepository postpaidPlanRepo;

    @Autowired
    private PushRecordToKafka pushRecordToKafka;

    @Autowired
    private ErrorRatedRecordRepository errorRatedRecordRepository;
    
    @Autowired
    private EntityMapper entityMapper;

    /**
     * Process an AAA record message from Kafka
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void processAAARecord(AAARecordMessage message) {
        try {
//            ratePackageRegistry.addValuesToRegistry();
//            ratePackageGroupMappingRegistry.addValuesToRegistry();
            log.info("Processing AAA record for customer: {}, session: {}",
                    message.getCustomerId(), message.getSessionId());

            // Validate message
            if (!message.isValid()) {
                log.error("Invalid AAA message: {}", message.getValidationErrorMessage());
                return;
            }

            // Calculate data usage if not provided
            message.calculateDataUsage();
            message.calculateSessionDuration();

            // Check if already processed
//            if (aaaRecordRepository.existsBySessionId(message.getSessionId())) {
//                log.warn("AAA record with session ID {} already exists, skipping", message.getSessionId());
//                return;
//            }

            // Save raw AAA record
            AAARecord aaaRecord = EntityMapper.convertAAARecordMessageToAAARecord(message);
            aaaRecord = aaaRecordRepository.save(aaaRecord);
            log.info("Saved raw AAA record with ID: {}", aaaRecord.getAaaRecordId());

            // Rate the AAA record
            RatedRecord ratedRecord = rateAAARecord(aaaRecord);
            if (ratedRecord != null) {
                ratedRecordRepository.save(ratedRecord);
                log.info("Successfully rated AAA record with ID: {}, final amount: {}",
                        ratedRecord.getRatedRecordId(), ratedRecord.getTotalCharge());
                pushRecordToKafka.pushRecordToActiveTopics(ratedRecord);
            } else {
                log.error("Failed to rate AAA record with ID: {}", aaaRecord.getAaaRecordId());
                aaaRecord.setProcessingStatus(RatingConstants.ERROR);
                aaaRecord.setErrorMessage("Rating failed");
                aaaRecordRepository.save(aaaRecord);
            }

        } catch (Exception e) {
            e.printStackTrace();
            log.error("Error processing AAA record: {}", e.getMessage(), e);
        }
    }

    /**
     * Rate an AAA record based on rate packages and customer plan
     */
    private RatedRecord rateAAARecord(AAARecord aaaRecord) {
        try {
            log.info("Rating AAA record for customer: {}, data usage: {} GB",
                    aaaRecord.getCustomerId(), aaaRecord.getTotalDataUsageGB());

            // Get customer plan mapping
            CustPlanMappping planMapping = custPlanMapppingRepository.findByCprId(Long.valueOf(aaaRecord.getCprId()));
            if (planMapping == null) {
                log.error("No plan mapping found for customer ID: {}", aaaRecord.getCustomerId());
                entityMapper.createErrorRatedRecord(aaaRecord, CheckpointConstants.PLAN_MAPPING_MISSING.name(), "No plan mapping found for customer ID: " + aaaRecord.getCustomerId());
                return null;
            }

            // Get postpaid plan
            Optional<PostpaidPlan> planOpt = postpaidPlanRepo.findById(planMapping.getPlanId());
            if (!planOpt.isPresent()) {
                log.error("Postpaid plan not found for plan ID: {}", planMapping.getPlanId());
                entityMapper.createErrorRatedRecord(aaaRecord, CheckpointConstants.POSTPAID_PLAN_NOT_FOUND.name(), "Postpaid plan not found for plan ID: " + planMapping.getPlanId());
                return null;
            }

            PostpaidPlan postpaidPlan = planOpt.get();

            // Get rate package mapping for NAS IP
            CopyOnWriteArrayList<RegexRatePackageMapping> mappings =
                    ratePackageGroupMappingRegistry.getRatePackageMappingsByGroupId(postpaidPlan.getPackageGroupId());

//            ratePackageGroupMappingRegistry.getByMappingGroupId1();

            if (!postpaidPlan.getAllowOverUsage()) {
                log.error("No rate package mapping found for Group ID: {}", postpaidPlan.getPackageGroupId());
                entityMapper.createErrorRatedRecord(aaaRecord, CheckpointConstants.ALLOW_OVER_USAGE_DISABLED.name(), "Allow Over Usage is not set so seting total charge and final Ammount as Zero for NAS IP: " + aaaRecord.getNasIp());
                return null;
            }

            if (mappings == null) {
                log.error("No rate package mapping found for Group ID: {}", postpaidPlan.getPackageGroupId());
                entityMapper.createErrorRatedRecord(aaaRecord, CheckpointConstants.RATE_PACKAGE_MAPPING_NOT_FOUND.name(), "No rate package mapping found for NAS IP: " + aaaRecord.getNasIp());
                return null;
            }

            RatePackage ratePackage = null;
            for (RegexRatePackageMapping mapping : mappings) {
                if (mapping.matches(aaaRecord)) {
                    ratePackage = mapping.getRatePackage();
                    break;
                }
            }

            if (ratePackage == null || ratePackage.getIsDeleted()) {
                log.error("Rate package not found in mapping for NAS IP: {}", aaaRecord.getNasIp());
                entityMapper.createErrorRatedRecord(aaaRecord, CheckpointConstants.RATE_PACKAGE_NOT_AVAILABLE.name(), "Rate package not found in mapping");
                return null;
            }

            // Calculate charges
            RatingResult ratingResult = calculateCharges(aaaRecord, ratePackage, postpaidPlan);
            if (ratingResult == null) {
                log.error("Failed to calculate charges for AAA record ID: {}", aaaRecord.getAaaRecordId());
                entityMapper.createErrorRatedRecord(aaaRecord, CheckpointConstants.CONFIGURATION_CHECK_ERROR.name(), "Failed to calculate charges");
                return null;
            }

            // Create rated record
            RatedRecord ratedRecord = EntityMapper.createRateRecord(aaaRecord, postpaidPlan, ratePackage, ratingResult);
            // Update AAA record status
            aaaRecord.setProcessingStatus(RatingConstants.RATED);
            aaaRecordRepository.save(aaaRecord);

            return ratedRecord;
        } catch (Exception e) {
            log.error("Error rating AAA record: {}", e.getMessage(), e);
            e.printStackTrace();
            entityMapper.createErrorRatedRecord(aaaRecord, CheckpointConstants.CONFIGURATION_CHECK_ERROR.name(), "Rating error: " + e.getMessage());
            return null;
        }
    }

    /**
     * Calculate charges based on rate package, postpaid plan and usage
     */

    public RatingResult calculateCharges(AbstractRate record, RatePackage ratePackage, PostpaidPlan postpaidPlan) {
        try {
            BigDecimal totalDataUsageBytes = record.getTotalDataUsageBytes();
            BigDecimal additionalUsage = BigDecimal.ZERO;

            String acctInputGigawords = record.getAcctInputGigawords();
            if (acctInputGigawords != null && !acctInputGigawords.isEmpty()) {
                BigDecimal inputUsage = new BigDecimal(acctInputGigawords)
                    .multiply(BigDecimal.valueOf(4))
                    .multiply(RatingConstants.BYTES_IN_GB);
                additionalUsage = additionalUsage.add(inputUsage);
            }

            String acctOutputGigawords = record.getAcctOutputGigawords();
            if (acctOutputGigawords != null && !acctOutputGigawords.isEmpty()) {
                BigDecimal outputUsage = new BigDecimal(acctOutputGigawords)
                    .multiply(BigDecimal.valueOf(4))
                    .multiply(RatingConstants.BYTES_IN_GB);
                additionalUsage = additionalUsage.add(outputUsage);
            }

            if (additionalUsage.compareTo(BigDecimal.ZERO) > 0) {
                totalDataUsageBytes = totalDataUsageBytes.add(additionalUsage);
                record.setTotalDataUsageBytes(totalDataUsageBytes);
            }

            BigDecimal totalCharge;
            if(postpaidPlan.getQuotatype().equalsIgnoreCase(RatingConstants.QUATA_TYPE_DATA)){
                totalCharge = calculatePulseBasedCharges(ratePackage, totalDataUsageBytes);
            }else if(postpaidPlan.getQuotatype().equalsIgnoreCase(RatingConstants.QUATA_TYPE_TIME)){
                BigDecimal sessionTimeSeconds = new BigDecimal(record.getAcctSessionTime());
                totalCharge = calculatePulseBasedCharges(ratePackage, sessionTimeSeconds);
            }else{
                log.error("Unsupported quota type: {}", postpaidPlan.getQuotatype());
                return null;
            }

            BigDecimal finalAmount = totalCharge;

            RatingResult result = new RatingResult();
            result.setRatePerUnit(new BigDecimal(ratePackage.getRatePerPulse()));
            result.setBaseCharge(totalCharge);
            result.setOverageCharge(BigDecimal.ZERO);
            result.setTotalCharge(totalCharge);
            result.setFinalAmount(finalAmount);
            result.setIncludedQuotaGB(BigDecimal.ZERO);
            result.setIncludedQuotaMB(BigDecimal.ZERO);
            
            if(postpaidPlan.getQuotatype().equalsIgnoreCase(RatingConstants.QUATA_TYPE_DATA)){
                result.setOverageUsageGB(UnitConverter.convertToRateUnit(totalDataUsageBytes, RatingConstants.BYTES, RatingConstants.GB));
                result.setOverageUsageMB(UnitConverter.convertToRateUnit(totalDataUsageBytes, RatingConstants.BYTES, RatingConstants.MB));
            }else if(postpaidPlan.getQuotatype().equalsIgnoreCase(RatingConstants.QUATA_TYPE_TIME)){
                result.setOverageUsageTimeInSeconds(record.getAcctSessionTime());
            }

            result.setUsagePercentage(BigDecimal.valueOf(100));
            return result;

        } catch (Exception e) {
            log.error("Error calculating charges: {}", e.getMessage(), e);
            return null;
        }
    }

    public static BigDecimal calculatePulseBasedCharges(RatePackage ratePackage, BigDecimal usedQuota) {
        if (usedQuota == null || usedQuota.compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("Invalid call duration: {}", usedQuota);
            return BigDecimal.ZERO;
        }

        PulseManagement pulse = ratePackage.getPulse();
        BigDecimal pulseSize = BigDecimal.valueOf(pulse.getPulseValue());
        BigDecimal pulseRate = new BigDecimal(ratePackage.getRatePerPulse());

        BigDecimal totalUsage;
        long consumedPulses;
        
        if(ratePackage.getServiceType().name().equalsIgnoreCase(RatingConstants.QUATA_TYPE_DATA)){
            totalUsage = UnitConverter.convertBytesToUnit(usedQuota, pulse.getPulseUnit());
            consumedPulses = UnitConverter.calculatePulses(totalUsage.longValue(), pulseSize.longValue(), ratePackage.getRoundingMode());
        }else if(ratePackage.getServiceType().name().equalsIgnoreCase(RatingConstants.QUATA_TYPE_TIME)){
            totalUsage = UnitConverter.convertSecondsToTimeUnit(usedQuota, pulse.getPulseUnit());
            consumedPulses = UnitConverter.calculateTimePulses(totalUsage, pulseSize, ratePackage.getRoundingMode());
        }else{
            //for voice service type
            BigDecimal durationInPulseUnit = UnitConverter.convertSecondsToTimeUnit(usedQuota, pulse.getPulseUnit());
            consumedPulses = UnitConverter.calculateTimePulses(durationInPulseUnit, pulseSize, ratePackage.getRoundingMode());
        }
        ratePackage.setConsumedPulses(String.valueOf(consumedPulses));
        return BigDecimal.valueOf(consumedPulses).multiply(pulseRate);
    }
} 
