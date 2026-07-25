package com.telco_ocs.OCS.ratingengine.cron;

import com.telco_ocs.OCS.entity.PostpaidPlan;
import com.telco_ocs.OCS.ratingengine.dto.RequestParameters;
import com.telco_ocs.OCS.ratingengine.model.*;
import com.telco_ocs.OCS.ratingengine.repos.ErrorRateRequestRepository;
import com.telco_ocs.OCS.ratingengine.repos.ErrorRatedRecordRepository;
import com.telco_ocs.OCS.ratingengine.repos.RatedRecordRepository;
import com.telco_ocs.OCS.ratingengine.services.ErrorConfigurationCheckService;
import com.telco_ocs.OCS.ratingengine.services.ErrorConfigurationCheckService.ConfigCheckResult;
import com.telco_ocs.OCS.ratingengine.enging.RatingEngineService;
import com.telco_ocs.OCS.ratingengine.services.ErrorRateRequestService;
import com.telco_ocs.OCS.ratingengine.utils.RatingResult;
import com.telco_ocs.OCS.ratingengine.utils.UnitConverter;
import com.telco_ocs.OCS.repository.PostpaidPlanRepository;
import com.telco_ocs.OCS.ratingengine.utils.RegistryUtils;
import com.telco_ocs.OCS.ratingengine.registry.RatePackageGroupMappingRegistry;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import javax.annotation.PreDestroy;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * ErrorRecoveryPollingScheduler - Refactored
 * Polls ErrorRateRequest records periodically (similar to ReRatePollingScheduler pattern)
 * - Fetches pending ErrorRateRequest records (max 2 concurrent)
 * - Uses optimistic locking with version field to claim requests
 * - For each claimed request, fetches ERROR records based on fetchQuery
 * - Performs configuration validation and re-rating on fetched records
 * - Routes successful records back to RatedRecord table
 * - Implements exponential backoff for better resource management
 * Pattern: Mirrors ReRatePollingScheduler structure
 * Execution: Separate ThreadPool with max 2 concurrent threads
 */
@Component
public class ErrorRecoveryPollingScheduler {

    private static final Logger log = LoggerFactory.getLogger(ErrorRecoveryPollingScheduler.class);

    // Thread pool and scheduler
    private final ThreadPoolExecutor workerPool;
    private final ScheduledExecutorService scheduler;

    // Thread-safe backoff management
    private final AtomicLong currentPollIntervalMs;
    private final AtomicInteger consecutiveEmptyPolls = new AtomicInteger(0);
    private final AtomicInteger attemptsAtMaxInterval = new AtomicInteger(0);
    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private final AtomicInteger maxRetryForErrorRateReqProcessing = new AtomicInteger(0);

    private static final int MAX_ATTEMPTS_AT_MAX_INTERVAL = 10;
    private static final int MAX_THREAD_THRESHOLD = 2;
    private static final int PAGE_SIZE = 1000; // Pagination size for ERROR records
    private static final int MAX_CONSECUTIVE_FAILURES = 5;

    @Autowired
    private ErrorRateRequestRepository errorRateRequestRepository;

    @Autowired
    private ErrorRateRequestService errorRateRequestService;

    @Autowired
    private ErrorRatedRecordRepository errorRatedRecordRepository;

    @Autowired
    private RatedRecordRepository ratedRecordRepository;

    @Autowired
    private PostpaidPlanRepository postpaidPlanRepository;

    @Autowired
    private ErrorConfigurationCheckService configCheckService;

    @Autowired
    private RatingEngineService ratingEngineService;

    @Autowired
    private RatePackageGroupMappingRegistry ratePackageGroupMappingRegistry;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Getter
        private final CronExecutorProperties properties;

    // Backoff configuration
    private final Double backoffFactor;
    private final Duration minInterval;
    private final Duration maxInterval;
    private final Integer multiplierUnit;

    public ErrorRecoveryPollingScheduler(CronExecutorProperties properties) {
        log.info("Initializing ErrorRecoveryPollingScheduler with properties: {}", properties);
        this.properties = properties;

        // Create worker pool with LinkedBlockingQueue for better task queuing
        this.workerPool = new ThreadPoolExecutor(
                properties.getCorePoolSize(),
                properties.getMaxPoolSize(),
                properties.getKeepAliveTime(),
                TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(properties.getQueueCapacity()),
                new ThreadPoolExecutor.CallerRunsPolicy()
        );

        // Create scheduler
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r ->
                new Thread(r, "ErrorRecovery-Scheduler"));

        this.minInterval = properties.getMinInterval();
        this.maxInterval = properties.getMaxInterval();
        this.backoffFactor = properties.getBackoffFactor();
        this.currentPollIntervalMs = new AtomicLong(minInterval.toMillis());
        this.multiplierUnit = properties.getMultiplierUnit();

        start();
    }

    /**
     * Start the scheduler
     */
    public void start() {
        log.info("Starting ErrorRecovery polling scheduler with initial interval: {} ms",
                currentPollIntervalMs.get());
        scheduleNextPoll(currentPollIntervalMs.get());
    }

    /**
     * Schedule next poll cycle
     */
    private void scheduleNextPoll(long delayMs) {
        scheduler.schedule(this::poll, delayMs, TimeUnit.MILLISECONDS);
    }

    /**
     * Main polling cycle
     */
    private void poll() {
        try {
            // Check if worker pool has capacity
            if (workerPool.getActiveCount() >= MAX_THREAD_THRESHOLD) {
                log.debug("Error Recovery :: Worker pool at capacity (active: {}), skipping poll",
                        workerPool.getActiveCount());
                return;
            }

            // Poll database for pending ErrorRateRequest records
            boolean foundAny = pollDbForErrorRateRequestsAndSubmit();

            // Reset backoff if work found
            if (foundAny) {
                resetBackoff();
                return;
            }

            // Apply exponential backoff if no work
            applyExponentialBackoff();

        } catch (Exception e) {
            log.error("Error Recovery :: Exception in poll cycle: {}", e.getMessage(), e);
            handlePollFailure();
        } finally {
            // Always schedule next poll
            scheduleNextPoll(currentPollIntervalMs.get());
        }
    }

    /**
     * Poll database with distributed locking to fetch and claim ErrorRateRequest records
     * Following same pattern as ReRatePollingScheduler
     */
    private boolean pollDbForErrorRateRequestsAndSubmit() {
        try {
            // Fetch and lock pending ErrorRateRequest records using optimistic locking
            List<ErrorRateRequest> requests = fetchAndLockPendingErrorRateRequests();

            if (requests.isEmpty()) return false;

            log.info("Error Recovery :: Found {} pending error rate requests", requests.size());

            // Submit requests for processing
            boolean anySubmitted = false;
            for (ErrorRateRequest request : requests) {
                try {
                    if (workerPool.getActiveCount() >= MAX_THREAD_THRESHOLD) throw new RuntimeException("Worker pool full, stopping submission");
                    submitErrorRateRequest(request);
                    anySubmitted = true;
                } catch (RejectedExecutionException e) {
                    log.warn("Error Recovery :: Task rejected for request {}, releasing lock",
                            request.getRequestId());
                    releaseErrorRateRequestLock(request.getRequestId());
                } catch (Exception e) {
                    log.error("Error Recovery :: Error submitting request {}: {}",
                            request.getRequestId(), e.getMessage());
                    releaseErrorRateRequestLock(request.getRequestId());
                }
            }

            return anySubmitted;

        } catch (Exception e) {
            log.error("Error Recovery :: Exception polling for error rate requests: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * Fetch and try to claim ErrorRateRequest records using optimistic locking
     * Similar to ReRatePollingScheduler pattern
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    private List<ErrorRateRequest> fetchAndLockPendingErrorRateRequests() {
        // Fetch PENDING ErrorRateRequest records
        List<ErrorRateRequest> candidates = errorRateRequestRepository
                .findPendingRequests()
                .parallelStream()
                .limit(MAX_THREAD_THRESHOLD)
                .collect(Collectors.toList());

        if (candidates.isEmpty()) return new ArrayList<>();

        List<ErrorRateRequest> claimed = new ArrayList<>();
        String instanceId = getInstanceIdentifier();

        // Try to claim each request using optimistic locking
        for (ErrorRateRequest request : candidates) {
            try {
                // Try to claim by updating status
                // JPA will check version automatically
                ErrorRateRequest fresh = errorRateRequestRepository
                        .findByRequestIdAndStatus(request.getRequestId(), "PENDING")
                        .orElse(null);

                if (fresh != null) {
                    fresh.setStatus("PROCESSING");
                    fresh.setModifiedBy(instanceId);
                    fresh.setModifiedAt(LocalDateTime.now());

                    // This save will fail with OptimisticLockingFailureException
                    // if another process already updated this record
                    errorRateRequestRepository.save(fresh);
                    claimed.add(fresh);
                    log.debug("Error Recovery :: Claimed request {} (version check passed)", fresh.getRequestId());
                }

            } catch (ObjectOptimisticLockingFailureException e) {
                // Another process claimed this request - skip it
                log.debug("Error Recovery :: Request {} already claimed by another process", request.getRequestId());
            } catch (Exception e) {
                log.error("Error Recovery :: Error claiming request {}: {}", request.getRequestId(), e.getMessage());
            }
        }

        log.info("Error Recovery :: Claimed {}/{} error rate requests using optimistic locking",
                claimed.size(), MAX_THREAD_THRESHOLD);
        return claimed;
    }

    /**
     * Release lock on ErrorRateRequest (in case of submission failure)
     */
    private void releaseErrorRateRequestLock(String requestId) {
        try {
            String sql = "UPDATE tblm_error_rate_request SET status = 'PENDING' WHERE request_id = ?";
            jdbcTemplate.update(sql, requestId);
            log.debug("Error Recovery :: Released lock for request {}", requestId);
        } catch (Exception e) {
            log.error("Error Recovery :: Error releasing lock for request {}: {}", requestId, e.getMessage());
        }
    }

    /**
     * Get unique instance identifier for distributed locking
     */
    private String getInstanceIdentifier() {
        try {
            String hostname = java.net.InetAddress.getLocalHost().getHostName();
            String pid = java.lang.management.ManagementFactory.getRuntimeMXBean().getName();

            if (pid.contains("@")) {
                pid = pid.split("@")[0];
            }

            return hostname + "-" + pid;
        } catch (Exception e) {
            log.warn("Error Recovery :: Failed to get instance identifier: {}", e.getMessage());
            return "instance-" + Thread.currentThread().getId() + "-" + System.currentTimeMillis();
        }
    }

    /**
     * Submit ErrorRateRequest to worker pool
     */
    public void submitErrorRateRequest(ErrorRateRequest request) {
        workerPool.setThreadFactory(new ErrorRateThreadFactory(request.getRequestId()));
        workerPool.execute(() -> errorRateProcess(request));
        log.info("Error Recovery :: Submitted request {} for processing", request.getRequestId());
    }

    /**
     * Main error recovery processing logic
     * Fetches ERROR records based on request's fetchQuery and processes them
     */
    private void errorRateProcess(ErrorRateRequest errorRateRequest) {
        long startTime = System.currentTimeMillis();
        int totalProcessed = 0;

        try {
            if (errorRateRequest.getFetchQuery() == null) {
                throw new RuntimeException("Fetch query is null for Error Rate Request: " +
                        errorRateRequest.getRequestId());
            }

            log.info("Error Recovery :: Starting error rate process for request: {}", errorRateRequest.getRequestId());

            // Process ERROR records in pages
            int offset = 0;
            AtomicBoolean hasMore = new AtomicBoolean(true);

            while (hasMore.get() && !Thread.currentThread().isInterrupted()) {
                List<ErrorRatedRecord> page = fetchErrorRecordsPage(errorRateRequest, offset);

                if (page.isEmpty()) {
                    hasMore.set(false);
                    log.debug("Error Recovery :: No ERROR records found for request: {} (offset: {})",
                            errorRateRequest.getRequestId(), offset);
                    break;
                }

                log.info("Error Recovery :: Fetched {} ERROR records (offset: {}, size: {})", page.size(), offset, PAGE_SIZE);

                // Check configuration for this batch
                List<ConfigCheckResult> checkResults = configCheckService.checkConfigurationBatch(page, errorRateRequest, maxRetryForErrorRateReqProcessing.get());

                // Filter and process not-ready records
                Boolean isNotReady = checkResults.parallelStream()
                        .anyMatch(item -> !item.isReady());

                log.info("Error Recovery :: Configuration check: record(s) are not ready to be rated: {}", isNotReady);

                // Process ready records
                if (isNotReady) throw new RuntimeException("Configuration Missing for the Error Rate Request : "+errorRateRequest.getRequestId()+" !");

                // Filter and process ready records
                List<ConfigCheckResult> readyResults = checkResults.parallelStream()
                        .filter(ConfigCheckResult::isReady)
                        .collect(Collectors.toList());

                totalProcessed += processReadyErrorRecords(readyResults);
                offset += PAGE_SIZE;
                hasMore.set(page.size() == PAGE_SIZE);

                // Small delay to prevent overwhelming the database
                if (hasMore.get()) {
                    Thread.sleep(100);
                }
            }

            long duration = System.currentTimeMillis() - startTime;
            log.info("Error Recovery :: Completed error rate request {}: processed {} records in {} ms",
                    errorRateRequest.getRequestId(), totalProcessed, duration);

            errorRateRequestService.editErrorRateStatus(errorRateRequest.getRequestId(), "COMPLETED");

        } catch (InterruptedException e) {
            log.warn("Error Recovery :: Process interrupted for request: {}", errorRateRequest.getRequestId());
            Thread.currentThread().interrupt();
            errorRateRequestService.editErrorRateStatus(errorRateRequest.getRequestId(), "INTERRUPTED");
        } catch (Exception e) {
            log.error("Error Recovery :: Failed error rate process for request {}: {}",
                    errorRateRequest.getRequestId(), e.getMessage(), e);
            maxRetryForErrorRateReqProcessing.incrementAndGet();
            errorRateRequestService.editErrorRateStatus(errorRateRequest.getRequestId(), "FAILED");
        }
    }

    /**
     * Fetch page of ERROR records based on ErrorRateRequest fetchQuery
     */
    private List<ErrorRatedRecord> fetchErrorRecordsPage(ErrorRateRequest request, int offset) {
        try {
            StringBuilder sql = new StringBuilder(request.getFetchQuery());

            // Build dynamic conditions from request parameters
            List<RequestParameters> requestParameters = RegistryUtils
                    .convertParameterStringToJson(request.getRequestParameters());
            List<Object> params = new ArrayList<>();

            if (!requestParameters.isEmpty()) {
                for (RequestParameters requestParam : requestParameters) {
                    sql.append(" AND ").append(requestParam.getParameterField()).append(" = ?");
                    params.add(requestParam.getParameterValue());
                }
            }

            // Append pagination
            sql.append(" LIMIT ? OFFSET ?");
            params.add(PAGE_SIZE);
            params.add(offset);

            return jdbcTemplate.query(sql.toString(), params.toArray(), (rs, rowNum) -> {
                ErrorRatedRecord rec = new ErrorRatedRecord();
                rec.setErrorRatedRecordId(rs.getLong("error_rated_record_id"));
                rec.setAaaRecordId(rs.getLong("aaa_record_id"));
                rec.setSessionId(rs.getString("session_id"));
                rec.setCustomerId(rs.getInt("customer_id"));
                rec.setUsername(rs.getString("username"));
                rec.setNasIp(rs.getString("nas_ip"));
                rec.setSessionStartTime(rs.getObject("session_start_time", LocalDateTime.class));
                rec.setSessionEndTime(rs.getObject("session_end_time", LocalDateTime.class));
                rec.setSessionDurationSeconds(rs.getLong("session_duration_seconds"));
                rec.setServiceType(rs.getString("service_type"));
                rec.setErrorMessage(rs.getString("error_message"));
                rec.setCreatedDate(rs.getObject("created_date", LocalDateTime.class));
                rec.setErrorRatedDate(rs.getObject("error_rated_date", LocalDateTime.class));
                rec.setCprId(rs.getString("cpr_id"));
                rec.setTotalDataUsageBytes(rs.getBigDecimal("total_data_usage_bytes"));
                rec.setOverageUsageTimeInSeconds(rs.getString("overage_usage_time_seconds"));
                rec.setModifiedDate(rs.getObject("modified_date", LocalDateTime.class));
                rec.setVersion(rs.getLong("version"));
                rec.setStatus("PROCESSING");
                return rec;
            });

        } catch (Exception e) {
            log.error("Error Recovery :: Exception fetching ERROR record page: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }

    /**
     * Process ready ERROR records and route to RatedRecord table
     */
    private int processReadyErrorRecords(List<ConfigCheckResult> readyResults) {
        int successCount = 0;

        for (ConfigCheckResult checkResult : readyResults) {
            try {
                ErrorRatedRecord errorRecord = checkResult.getErrorRatedRecord();
                PostpaidPlan postpaidPlan = checkResult.getPostpaidPlan();
                RatePackage ratePackage = checkResult.getRatePackage();

                // Validate required entities
                if (errorRecord == null || postpaidPlan == null || ratePackage == null) {
                    log.warn("Error Recovery :: Missing required entities for ERROR record: {}",
                            errorRecord != null ? errorRecord.getErrorRatedRecordId() : "null");
                    continue;
                }

                log.debug("Error Recovery :: Rating for ERROR record: {} (Session: {})",
                        errorRecord.getErrorRatedRecordId(), errorRecord.getSessionId());

                // Calculate charges using RatingEngineService
                RatingResult ratingResult = ratingEngineService.calculateCharges(
                        errorRecord, ratePackage, postpaidPlan);

                if (ratingResult == null) {
                    log.error("Error Recovery :: Failed to calculate charges for ERROR record: {}",
                            errorRecord.getErrorRatedRecordId());
                    continue;
                }

                // Create RatedRecord from ErrorRatedRecord
                RatedRecord ratedRecord = convertErrorRecordToRated(
                        errorRecord, ratingResult, postpaidPlan, ratePackage);

                // Save to RatedRecord table
                ratedRecordRepository.save(ratedRecord);

                // Delete from ErrorRatedRecord table (successful routing)
                errorRatedRecordRepository.deleteById(errorRecord.getErrorRatedRecordId());

                log.info("✅ Error Recovery :: Successfully re-rated ERROR record: {} (Session: {})",
                        errorRecord.getErrorRatedRecordId(), errorRecord.getSessionId());

                successCount++;

            } catch (Exception e) {
                log.error("Error Recovery :: Exception processing record: {}", e.getMessage(), e);
            }
        }

        return successCount;
    }

    /**
     * Convert ErrorRatedRecord to RatedRecord after successful re-rating
     */
    private RatedRecord convertErrorRecordToRated(
            ErrorRatedRecord errorRecord,
            RatingResult ratingResult,
            PostpaidPlan postpaidPlan,
            RatePackage ratePackage) {

        RatedRecord ratedRecord = new RatedRecord();

        // Core data from error record
        ratedRecord.setAaaRecordId(errorRecord.getAaaRecordId());
        ratedRecord.setSessionId(errorRecord.getSessionId());
        ratedRecord.setCustomerId(errorRecord.getCustomerId());
        ratedRecord.setUsername(errorRecord.getUsername());
        ratedRecord.setNasIp(errorRecord.getNasIp());

        // Session data
        ratedRecord.setSessionStartTime(errorRecord.getSessionStartTime());
        ratedRecord.setSessionEndTime(errorRecord.getSessionEndTime());
        ratedRecord.setSessionDurationSeconds(errorRecord.getSessionDurationSeconds());
        ratedRecord.setServiceType(errorRecord.getServiceType());

        // Plan information
        ratedRecord.setPostpaidPlanId(postpaidPlan.getId());
        ratedRecord.setPostpaidPlanName(postpaidPlan.getName());
        ratedRecord.setPlanGroup(postpaidPlan.getPlanGroup());
        ratedRecord.setPlanType(postpaidPlan.getPlantype());

        // Rate package information
        ratedRecord.setRatePackageId(ratePackage.getId());
        ratedRecord.setRatePackageName(ratePackage.getPackageName());

        // Rate configuration
        ratedRecord.setRatePerUnit(ratingResult.getRatePerUnit());
        ratedRecord.setRateUnit(ratePackage.getPulse().getPulseUnit());
        ratedRecord.setRoundingMode(ratePackage.getRoundingMode());

        // Charging information from rating result
        ratedRecord.setOverageCharge(ratingResult.getOverageCharge());
        ratedRecord.setTotalCharge(ratingResult.getTotalCharge());
        ratedRecord.setTaxAmount(ratingResult.getTaxAmount());

        // Usage information
        ratedRecord.setIncludedQuotaMB(ratingResult.getIncludedQuotaGB());
        ratedRecord.setIncludedQuotaGB(ratingResult.getIncludedQuotaGB());

        if (postpaidPlan.getQuotatype().equalsIgnoreCase("DATA")) {
            ratedRecord.setTotalDataUsageBytes(UnitConverter.convertMbToBytes(ratingResult.getOverageUsageMB()));
        } else if (postpaidPlan.getQuotatype().equalsIgnoreCase("TIME")) {
            ratedRecord.setOverageUsageTimeInSeconds(ratingResult.getOverageUsageTimeInSeconds());
        }

        ratedRecord.setUsagePercentage(ratingResult.getUsagePercentage());
        ratedRecord.setChargeblePulses(ratePackage.getConsumedPulses());

        // Rating status (now RATED after recovery)
        ratedRecord.setRatingStatus("RATED");
        ratedRecord.setRatingErrorMessage(null);
        ratedRecord.setRatingDate(LocalDateTime.now());
        ratedRecord.setRatedBy("RATING_ENGINE");

        // Audit
        ratedRecord.setCreatedDate(errorRecord.getCreatedDate());
        ratedRecord.setModifiedDate(LocalDateTime.now());

        return ratedRecord;
    }

    /**
     * Apply exponential backoff when no ready records found
     */
    private void applyExponentialBackoff() {
        int emptyCount = consecutiveEmptyPolls.incrementAndGet();

        boolean reachedMaxInterval = (currentPollIntervalMs.get() >= maxInterval.toMillis());

        if (!reachedMaxInterval) {
            currentPollIntervalMs.updateAndGet(current -> {
                double exponent = (double) emptyCount / multiplierUnit;
                double multiplier = Math.pow(backoffFactor, exponent);
                long nextInterval = (long) (minInterval.toMillis() * multiplier);
                nextInterval = Math.min(nextInterval, maxInterval.toMillis());

                log.debug("Error Recovery :: Applying backoff-> empty polls = {}, exponent = {}, multiplier = {}, next interval = {} ms",
                        emptyCount, exponent, multiplier, nextInterval);

                return nextInterval;
            });
            return;
        }

        int attemptsAtMax = attemptsAtMaxInterval.incrementAndGet();

        log.info("Error Recovery :: Reached max interval ({} ms). Attempt {} of {} at max interval.",
                currentPollIntervalMs.get(), attemptsAtMax, MAX_ATTEMPTS_AT_MAX_INTERVAL);

        if (attemptsAtMax >= MAX_ATTEMPTS_AT_MAX_INTERVAL) {
            log.info("Error Recovery :: Max interval attempts ({}) reached. Resetting to minimum interval ({} ms).",
                    MAX_ATTEMPTS_AT_MAX_INTERVAL, minInterval.toMillis());

            consecutiveEmptyPolls.set(0);
            attemptsAtMaxInterval.set(0);
            currentPollIntervalMs.set(minInterval.toMillis());
        }
    }

    /**
     * Reset backoff when work found
     */
    private void resetBackoff() {
        consecutiveEmptyPolls.set(0);
        attemptsAtMaxInterval.set(0);
        long resetInterval = minInterval.toMillis();
        currentPollIntervalMs.set(resetInterval);
        log.debug("Error Recovery :: Backoff reset-> found work, interval reset to {} ms", resetInterval);
    }

    /**
     * Handle poll failures
     */
    private void handlePollFailure() {
        int failures = consecutiveFailures.incrementAndGet();

        if (failures >= MAX_CONSECUTIVE_FAILURES) {
            log.error("Error Recovery :: Maximum consecutive failures reached ({}), entering recovery mode",
                    failures);
            currentPollIntervalMs.set(Duration.ofMinutes(5).toMillis());
            consecutiveFailures.set(0);
        } else {
            currentPollIntervalMs.updateAndGet(current ->
                    Math.min(current * 2, maxInterval.toMillis())
            );
        }
    }

    /**
     * Shutdown scheduler
     */
    @PreDestroy
    public void shutdown() {
        log.info("Error Recovery :: Shutting down ErrorRecoveryPollingScheduler...");

        scheduler.shutdown();
        workerPool.shutdown();

        try {
            if (!scheduler.awaitTermination(30, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
            if (!workerPool.awaitTermination(60, TimeUnit.SECONDS)) {
                workerPool.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            workerPool.shutdownNow();
            Thread.currentThread().interrupt();
        }

        log.info("Error Recovery :: ErrorRecoveryPollingScheduler shutdown complete");
    }
}
