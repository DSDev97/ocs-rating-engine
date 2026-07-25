package com.telco_ocs.OCS.ratingengine.services;

import com.telco_ocs.OCS.entity.CustPlanMappping;
import com.telco_ocs.OCS.entity.PostpaidPlan;
import com.telco_ocs.OCS.ratingengine.constants.CheckpointConstants;
import com.telco_ocs.OCS.ratingengine.cron.CronExecutorProperties;
import com.telco_ocs.OCS.ratingengine.model.ErrorConfigCheckResult;
import com.telco_ocs.OCS.ratingengine.model.ErrorRateRequest;
import com.telco_ocs.OCS.ratingengine.model.ErrorRatedRecord;
import com.telco_ocs.OCS.ratingengine.model.RatePackage;
import com.telco_ocs.OCS.ratingengine.registry.RatePackageGroupMappingRegistry;
import com.telco_ocs.OCS.ratingengine.repos.ErrorConfigCheckResultRepository;
import com.telco_ocs.OCS.ratingengine.repos.ErrorRatedRecordRepository;
import com.telco_ocs.OCS.ratingengine.utils.RegexRatePackageMapping;
import com.telco_ocs.OCS.repository.CustPlanMappingRepository;
import com.telco_ocs.OCS.repository.PostpaidPlanRepository;
import lombok.AllArgsConstructor;
import lombok.Data;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

@Service("ratingEngineErrorConfigurationCheckService")
public class ErrorConfigurationCheckService {

    Logger log = LoggerFactory.getLogger(ErrorConfigurationCheckService.class);

    @Autowired
    private CustPlanMappingRepository custPlanMappingRepository;

    @Autowired
    private PostpaidPlanRepository postpaidPlanRepository;

    @Autowired
    private RatePackageGroupMappingRegistry ratePackageGroupMappingRegistry;

    @Autowired
    private ErrorConfigCheckResultRepository errorConfigCheckResultRepository;

    @Autowired
    private ErrorRatedRecordRepository errorRatedRecordRepository;

    @Autowired
    private CronExecutorProperties cronExecutorProperties;

    /**
     * Check if ERROR record configuration is ready for re-rating
     *
     * @param errorRecord The ERROR record to validate
     * @return ConfigCheckResult with detailed status
     */
    public ConfigCheckResult checkConfiguration(ErrorRatedRecord errorRecord) {
        log.info("Starting configuration check for ERROR record: {}", errorRecord.getErrorRatedRecordId());

        ConfigCheckResult result = new ConfigCheckResult();
        result.setErrorRatedRecord(errorRecord);
        String errorMessage;

        try {
            // ========== CHECKPOINT 1: Plan Mapping ==========
            log.debug("Checkpoint 1: Checking Plan Mapping for Customer: {}", errorRecord.getCustomerId());
            //Need to extract plan mapping directly from cprId which is derived from AAARecord...
            if(errorRecord.getCprId() == null) throw new RuntimeException("CPR Id Got Null, Please Check!");
            CustPlanMappping planMapping = custPlanMappingRepository.findByCprId(Long.parseLong(errorRecord.getCprId()));
            if (planMapping == null) {
                errorMessage = "No any plan mapping(s) found for Customer ID: " + errorRecord.getCustomerId();
                result.addFailure(CheckpointConstants.PLAN_MAPPING_MISSING.name(),errorMessage);
                log.warn("❌ Plan Mapping missing for Customer: {}", errorRecord.getCustomerId());
                result.setOriginalError(errorMessage);
                return result; // Stop here if plan mapping is missing
            }
            result.addSuccess(CheckpointConstants.PLAN_MAPPING_AVAILABLE.name(), "Plan mapping found");

            // ========== CHECKPOINT 2: Postpaid Plan ==========
            log.debug("Checkpoint 2: Checking Postpaid Plan ID: {}", planMapping.getPlanId());
            Optional<PostpaidPlan> planOpt = postpaidPlanRepository.findById(planMapping.getPlanId());

            if (!planOpt.isPresent()) {
                errorMessage = "Postpaid plan not found for ID: " + planMapping.getPlanId();
                result.addFailure(CheckpointConstants.POSTPAID_PLAN_NOT_FOUND.name(),errorMessage);
                log.warn("❌ Postpaid Plan not found for ID: {}", planMapping.getPlanId());
                result.setOriginalError(errorMessage);
                return result; // Stop here
            }

            PostpaidPlan postpaidPlan = planOpt.get();
            result.setPostpaidPlan(postpaidPlan);
            result.addSuccess(CheckpointConstants.POSTPAID_PLAN_AVAILABLE.name(), "Postpaid plan found and active");

            // ========== CHECKPOINT 3: Allow Over Usage ==========
            log.debug("Checkpoint 3: Checking Allow Over Usage flag");
            if (!postpaidPlan.getAllowOverUsage()) {
                errorMessage = "Allow Over Usage flag is disabled for plan: " + postpaidPlan.getId();
                result.addFailure(CheckpointConstants.ALLOW_OVER_USAGE_DISABLED.name(), errorMessage);
                log.warn("❌ Allow Over Usage is not enabled for Plan: {}", postpaidPlan.getId());
                result.setOriginalError(errorMessage);
                return result; // Stop here
            }
            result.addSuccess(CheckpointConstants.ALLOW_OVER_USAGE_ENABLED.name(), "Allow Over Usage is enabled");

            // ========== CHECKPOINT 4: Rate Package Group Mapping ==========
            log.debug("Checkpoint 4: Checking Rate Package Group Mapping for Group ID: {}", postpaidPlan.getPackageGroupId());
            if(postpaidPlan.getPackageGroupId() == null) throw new RuntimeException("Package Group Id Got Null, Please Check!");
            CopyOnWriteArrayList<RegexRatePackageMapping> mappings =
                    ratePackageGroupMappingRegistry.getRatePackageMappingsByGroupId(postpaidPlan.getPackageGroupId());

            if (mappings == null || mappings.isEmpty()) {
                errorMessage = "No rate package mapping found for Group ID: " + postpaidPlan.getPackageGroupId();
                result.addFailure(CheckpointConstants.RATE_PACKAGE_MAPPING_NOT_FOUND.name(), errorMessage);
                log.warn("❌ Rate Package Mapping not found for Group ID: {}", postpaidPlan.getPackageGroupId());
                result.setOriginalError(errorMessage);
                return result; // Stop here
            }
            result.addSuccess(CheckpointConstants.RATE_PACKAGE_MAPPING_AVAILABLE.name(), "Rate package mappings found: " + mappings.size());

            // ========== CHECKPOINT 5: Rate Package Exists & Not Deleted ==========
            log.debug("Checkpoint 5: Checking Rate Package availability and status");

            RatePackage ratePackage = null;
            for (RegexRatePackageMapping mapping : mappings) {
                if (mapping.matches(errorRecord)) {
                    ratePackage = mapping.getRatePackage();
                    break;
                }
            }

            if (ratePackage == null) {
                errorMessage = "No valid (non-deleted) rate package found in mappings";
                result.addFailure(CheckpointConstants.RATE_PACKAGE_NOT_AVAILABLE.name(), errorMessage);
                log.warn("❌ Rate Package not available or deleted for NAS IP: {}",
                        errorRecord.getNasIp());
                result.setOriginalError(errorMessage);
                return result; // Stop here
            }
            result.setRatePackage(ratePackage);
            result.addSuccess(CheckpointConstants.RATE_PACKAGE_AVAILABLE.name(),
                    "Rate package available: " + ratePackage.getPackageName());

            // ALL CHECKS PASSED
            result.setReady(true);
            log.info("✅ All configuration checks PASSED for ERROR record: {}",
                    errorRecord.getErrorRatedRecordId());

        } catch (Exception e) {
            log.error("Error during configuration check: {}", e.getMessage(), e);
            result.addFailure(CheckpointConstants.CONFIGURATION_CHECK_ERROR.name(),
                    "Exception during check: " + e.getMessage());
        }

        return result;
    }

    /**
     * Check configuration for multiple ERROR records
     * Useful for batch operations
     */
    public List<ConfigCheckResult> checkConfigurationBatch(List<ErrorRatedRecord> errorRecords, ErrorRateRequest request, Integer maxRetryProcessCount) {
        log.info("Starting batch configuration check for {} records", errorRecords.size());

        List<ConfigCheckResult> results = new ArrayList<>();

        for (ErrorRatedRecord record : errorRecords) {
            try {
                ConfigCheckResult result = checkConfiguration(record);
                if (!result.isReady()){
                    record.setStatus("PROCESSING_FAILED");
                    record.setModifiedDate(LocalDateTime.now());
                    result.setErrorRatedRecord(record);
                }
                createOrUpdateErrorConfigCheckResult(result, request);
                results.add(result);
            } catch (Exception e) {
                log.error("Error checking configuration for record {}: {}",
                        record.getErrorRatedRecordId(), e.getMessage());

                ConfigCheckResult errorResult = new ConfigCheckResult();
                errorResult.setErrorRatedRecord(record);
                errorResult.setReady(false);
                errorResult.addFailure("BATCH_CHECK_ERROR", e.getMessage());
                results.add(errorResult);
            }
        }

        long readyCount = results.parallelStream().filter(ConfigCheckResult::isReady).count();
        log.info("Batch check completed: {} ready, {} not ready",
                readyCount, results.size() - readyCount);

        return results;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void createOrUpdateErrorConfigCheckResult(ConfigCheckResult result, ErrorRateRequest request) {
        ErrorConfigCheckResult configCheckResultEntity = new ErrorConfigCheckResult();
        Optional<ErrorConfigCheckResult> errorConfigCheckResultOptional = errorConfigCheckResultRepository.findErrorConfigCheckResultByErrorRatedRecord_ErrorRatedRecordId(result.getErrorRatedRecord().getErrorRatedRecordId());
        AtomicLong errorConfigResultId = new AtomicLong();
        errorConfigCheckResultOptional.ifPresent(errorConfigCheckResult ->  errorConfigResultId.set(errorConfigCheckResult.getId()));
        try {
            configCheckResultEntity.setId(errorConfigResultId.get());
            configCheckResultEntity.setSuccessfulChecks(result.getSuccessfulChecks().toString());
            configCheckResultEntity.setFailures(result.getFailures().toString());
            configCheckResultEntity.setErrorMessage(result.getOriginalError());
            configCheckResultEntity.setReady(result.isReady());
            configCheckResultEntity.setErrorRatedRecord(result.getErrorRatedRecord());
            if (request != null) configCheckResultEntity.setErrorRateReqId(request.getRequestId());
            log.info("Saving the error config result record: {}", configCheckResultEntity);
            errorConfigCheckResultRepository.save(configCheckResultEntity);
        } catch (Exception e) {
            log.error("Exception occurred while saving the error config result record: {}", e.getMessage());

            // Fetch fresh data and retry
            Optional<ErrorConfigCheckResult> fresh = errorConfigCheckResultRepository.findById(errorConfigResultId.get());
            fresh.ifPresent(errorConfigCheckResult -> errorConfigCheckResultRepository.save(errorConfigCheckResult));
        }
    }

    /**
     * Result DTO for Configuration Check
     */
    @Data
    @AllArgsConstructor
    public static class ConfigCheckResult {
        private ErrorRatedRecord errorRatedRecord;
        private String originalError;
        private RatePackage ratePackage;
        private PostpaidPlan postpaidPlan;
        private Boolean ready = false;
        private List<String> successfulChecks;
        private List<String> failures;

        public ConfigCheckResult() {
            this.successfulChecks = new ArrayList<>();
            this.failures = new ArrayList<>();
        }

        public void addSuccess(String checkpoint, String message) {
            this.successfulChecks.add("✔ " + checkpoint + ": " + message);
        }

        public void addFailure(String checkpoint, String message) {
            this.failures.add("❌ " + checkpoint + ": "+ message);
        }

        public boolean isReady() {
            return ready && failures.isEmpty();
        }
    }
}
