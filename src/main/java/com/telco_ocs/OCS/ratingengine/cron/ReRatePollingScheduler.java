package com.telco_ocs.OCS.ratingengine.cron;

import com.telco_ocs.OCS.entity.PostpaidPlan;
import com.telco_ocs.OCS.ratingengine.dto.RequestParameters;
import com.telco_ocs.OCS.ratingengine.model.ReRateRequest;
import com.telco_ocs.OCS.ratingengine.constants.RatingConstants;
import com.telco_ocs.OCS.ratingengine.enging.RatingEngineService;
import com.telco_ocs.OCS.ratingengine.model.RatePackage;
import com.telco_ocs.OCS.ratingengine.model.RatedRecord;
import com.telco_ocs.OCS.ratingengine.registry.RatePackageGroupMappingRegistry;
import com.telco_ocs.OCS.ratingengine.repos.RatedRecordRepository;
import com.telco_ocs.OCS.ratingengine.utils.EntityMapper;
import com.telco_ocs.OCS.ratingengine.utils.RatingResult;
import com.telco_ocs.OCS.ratingengine.utils.RegexRatePackageMapping;
import com.telco_ocs.OCS.ratingengine.utils.RegistryUtils;
import com.telco_ocs.OCS.repository.PostpaidPlanRepository;
import com.telco_ocs.OCS.ratingengine.repos.ReRateRequestRepository;
import com.telco_ocs.OCS.ratingengine.services.ReRateRequestService;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import javax.annotation.PreDestroy;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Component
public class ReRatePollingScheduler {

        private final Logger log = LoggerFactory.getLogger(ReRatePollingScheduler.class);
        private final ThreadPoolExecutor workerPool;
        private final ScheduledExecutorService scheduler;

        // Thread-safe backoff management
        private final AtomicLong currentPollIntervalMs;
        private final AtomicInteger consecutiveEmptyPolls = new AtomicInteger(0);
        private final AtomicInteger attemptsAtMaxInterval = new AtomicInteger(0);
        private final AtomicInteger consecutiveFailures = new AtomicInteger(0);

        private static final int MAX_ATTEMPTS_AT_MAX_INTERVAL = 10;
        private static final int MAX_THREAD_THRESHOLD = 2;
        private static final int PAGE_SIZE = 1000; // Pagination size
        private static final int MAX_CONSECUTIVE_FAILURES = 5;

        @Autowired
        private ReRateRequestRepository reRateRequestRepository;

        @Autowired
        private ReRateRequestService reRateRequestService;

        @Getter
        private final CronExecutorProperties properties;

        @Autowired
        private JdbcTemplate jdbcTemplate;

        @Autowired
        private RatedRecordRepository ratedRecordRepository;

        @Autowired
        private PostpaidPlanRepository postpaidPlanRepo;

        @Autowired
        private RatePackageGroupMappingRegistry ratePackageGroupMappingRegistry;

        @Autowired
        private RatingEngineService ratingEngineService;

        // Backoff configuration
        private final Double backoffFactor;
        private final Duration minInterval;
        private final Duration maxInterval;
        private final Integer multiplierUnit;

    public ReRatePollingScheduler(CronExecutorProperties properties) {
        log.info("Initializing ReRatePollingScheduler with properties: {}", properties);
        this.properties = properties;

        // Use LinkedBlockingQueue instead of SynchronousQueue for better task queuing
        this.workerPool = new ThreadPoolExecutor(
                properties.getCorePoolSize(),
                properties.getMaxPoolSize(),properties.getKeepAliveTime(),
                TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(properties.getQueueCapacity()), // Queue up to 10 tasks
                new ThreadPoolExecutor.CallerRunsPolicy() // Fallback policy
        );

        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> new Thread(r, "ReRate-Scheduler"));

        this.minInterval = properties.getMinInterval();
        this.maxInterval = properties.getMaxInterval();
        this.backoffFactor = properties.getBackoffFactor();
        this.currentPollIntervalMs = new AtomicLong(minInterval.toMillis());
        this.multiplierUnit = properties.getMultiplierUnit();

        start();
    }

    public void start() {
        log.info("Starting ReRate polling scheduler with initial interval: {} ms", currentPollIntervalMs.get());
        scheduleNextPoll(currentPollIntervalMs.get());
    }

    private void scheduleNextPoll(long delayMs) {
        scheduler.schedule(this::poll, delayMs, TimeUnit.MILLISECONDS);
    }

    private void poll() {
        try {
            // Check if worker pool has capacity
            if (workerPool.getActiveCount() >= MAX_THREAD_THRESHOLD) {
                log.debug("Worker pool at capacity, skipping the poll...");
                return;
            }

            // Going to poll the pending rate requests...
            boolean foundAny = pollDbForNewRequestsAndSubmit();

            // Reset the scheduled interval on successful poll if needed...
            if (foundAny) {
                resetBackoff();
                return;
            }

            // Apply an exponential backoff strategy...
            applyExponentialBackoff();
        } catch (Exception e) {
            log.error("Exception in poll cycle: {}", e.getMessage(), e);
            handlePollFailure();
        } finally {
            // Always schedule next poll (prevent infinite blocking)
            scheduleNextPoll(currentPollIntervalMs.get());
        }
    }

    /**
     * Thread-safe exponential backoff implementation with proper progression
     * and reset logic once max interval attempts are exhausted
     */
    private void applyExponentialBackoff() {
        int emptyCount = consecutiveEmptyPolls.incrementAndGet();

        // Check if we've reached the maximum interval
        boolean reachedMaxInterval = (currentPollIntervalMs.get() >= maxInterval.toMillis());

        if(!reachedMaxInterval) {
            currentPollIntervalMs.updateAndGet(current -> {
                // Calculate the exponent based on empty polls and multiplier unit
                // This ensures continuous progression: every 'multiplierUnit' empty polls increases the exponent by 1
                double exponent = (double) emptyCount / multiplierUnit;

                // Calculate next interval with exponential backoff: minInterval * (backoffFactor ^ exponent)
                double multiplier = Math.pow(backoffFactor, exponent);
                long nextInterval = (long) (minInterval.toMillis() * multiplier);

                // Ensure we don't exceed max intervals
                nextInterval = Math.min(nextInterval, maxInterval.toMillis());

                log.debug("Applying backoff: empty polls = {}, exponent = {}, multiplier = {}, next interval = {} ms",
                        emptyCount, exponent, multiplier, nextInterval);

                return nextInterval;
            });
            return;
        }

        int attemptsAtMax = attemptsAtMaxInterval.incrementAndGet();

        log.info("Reached max interval ({} ms). Attempt {} of {} at max interval.",
                currentPollIntervalMs.get(), attemptsAtMax, MAX_ATTEMPTS_AT_MAX_INTERVAL);

        // Reset to minimum interval after MAX_ATTEMPTS_AT_MAX_INTERVAL
        if (attemptsAtMax >= MAX_ATTEMPTS_AT_MAX_INTERVAL) {
            log.info("Max interval attempts ({}) reached. Resetting to minimum interval ({} ms).", MAX_ATTEMPTS_AT_MAX_INTERVAL, minInterval.toMillis());

            // Full reset
            consecutiveEmptyPolls.set(0);
            attemptsAtMaxInterval.set(0);
            currentPollIntervalMs.set(minInterval.toMillis());
        }
    }

    /**
     * Reset backoff when work is found
     */
    private void resetBackoff() {
        consecutiveEmptyPolls.set(0);
        attemptsAtMaxInterval.set(0);
        long resetInterval = minInterval.toMillis();
        currentPollIntervalMs.set(resetInterval);
        log.debug("Backoff reset: found work, interval reset to {} ms", resetInterval);
    }

        /**
         * Handle poll failures with circuit breaker pattern
         */
        private void handlePollFailure() {
            int failures = consecutiveFailures.incrementAndGet();

            if (failures >= MAX_CONSECUTIVE_FAILURES) {
                log.error("Maximum consecutive failures reached ({}), entering recovery mode",
                        failures);
                // Enter recovery mode with longer interval
                currentPollIntervalMs.set(Duration.ofMinutes(5).toMillis());
                consecutiveFailures.set(0); // Reset after entering recovery
            } else {
                // Apply gradual backoff on failures
                currentPollIntervalMs.updateAndGet(current ->
                        Math.min(current * 2, maxInterval.toMillis())
                );
            }
        }

        /**
         * Poll database with distributed locking to prevent race conditions
         */
        private boolean pollDbForNewRequestsAndSubmit() {
            try {
                // Fetch pending requests with distributed locking
                List<ReRateRequest> requests = fetchAndLockPendingRequests();

                if (requests.isEmpty()) return false;

                log.info("Found {} pending re-rate requests", requests.size());

                // Submit requests for processing
                boolean anySubmitted = false;
                for (ReRateRequest request : requests) {
                    try {
                        if (workerPool.getActiveCount() >= MAX_THREAD_THRESHOLD) throw new RuntimeException("Worker pool full, stopping submission");

                        submitRequest(request);
                        anySubmitted = true;

                    } catch (RejectedExecutionException e) {
                        log.warn("Task rejected for request {}, releasing lock",
                                request.getRequestId());
                        releaseRequestLock(request.getRequestId());
                    } catch (Exception e) {
                        log.error("Error submitting request {}: {}",
                                request.getRequestId(), e.getMessage());
                        releaseRequestLock(request.getRequestId());
                    }
                }

                return anySubmitted;

            } catch (Exception e) {
                log.error("Error polling for requests: {}", e.getMessage(), e);
                return false;
            }
        }

    /**
     * Fetch and try to claim requests using optimistic locking
     * No explicit LOCKED status needed - version field handles concurrency
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    private List<ReRateRequest> fetchAndLockPendingRequests() {

        // Fetch PENDING requests (no locking)
        List<ReRateRequest> candidates = reRateRequestRepository
                .findPendingRequests().parallelStream().limit(MAX_THREAD_THRESHOLD).collect(Collectors.toList());

        if (candidates.isEmpty()) return new ArrayList<>();

        List<ReRateRequest> claimed = new ArrayList<>();
        String instanceId = getInstanceIdentifier();

        // Try to claim each request
        for (ReRateRequest request : candidates) {
            try {
                // Try to claim by updating status
                // JPA will check version automatically
                ReRateRequest fresh = reRateRequestRepository.findByRequestIdAndStatus(request.getRequestId(), "PENDING")
                        .orElse(null);

                if (fresh != null) {
                    fresh.setStatus("IN_PROGRESS");
                    fresh.setModifiedBy(instanceId);
                    fresh.setModifiedAt(LocalDateTime.now());

                    // ⭐ This save will fail with OptimisticLockingFailureException
                    // if another process already updated this record
                    reRateRequestRepository.save(fresh);
                    claimed.add(fresh);
                    log.debug("Claimed request {} (version check passed)", fresh.getRequestId());
                }

            } catch (org.springframework.orm.ObjectOptimisticLockingFailureException e) {
                // Another process claimed this request - skip it
                log.debug("Request {} already claimed by another process", request.getRequestId());
            } catch (Exception e) {
                log.error("Error claiming request {}: {}", request.getRequestId(), e.getMessage());
            }
        }

        log.info("Claimed {}/{} requests using optimistic locking", claimed.size(), MAX_THREAD_THRESHOLD);
        return claimed;
    }

        /**
         * Release lock on request (in case of submission failure)
         */
        private void releaseRequestLock(String requestId) {
            String sql = "UPDATE re_rate_request SET status = 'PENDING' WHERE request_id = ?";
            jdbcTemplate.update(sql, requestId);
        }

        /**
         * Get unique instance identifier for distributed locking
         */
        private String getInstanceIdentifier() {
            try {
                String hostname = java.net.InetAddress.getLocalHost().getHostName();
                String pid = java.lang.management.ManagementFactory.getRuntimeMXBean().getName();

                // RuntimeMXBean.getName() returns "pid@hostname"
                // Extract just the PID part
                if (pid.contains("@")) {
                    pid = pid.split("@")[0];
                }

                return hostname + "-" + pid;
            } catch (Exception e) {
                log.warn("Failed to get instance identifier: {}", e.getMessage());
                // Fallback: Use thread ID + timestamp for uniqueness
                return "instance-" + Thread.currentThread().getId() + "-" + System.currentTimeMillis();
            }
        }

        /**
         * Submit request to worker pool
         */
        public void submitRequest(ReRateRequest request) {
            workerPool.setThreadFactory(new ReRatedThreadFactory(request.getRequestId()));
            workerPool.execute(() -> reRateProcess(request));
            log.info("Submitted request {} for processing", request.getRequestId());
        }

        /**
         * Main re-rate processing logic with pagination
         */
    private void reRateProcess(ReRateRequest reRateRequest) {
        long startTime = System.currentTimeMillis();
        int totalProcessed = 0;
         try {
             if (reRateRequest.getFetchQuery() == null) {
                 throw new RuntimeException("Fetch query is null for request: " +
                         reRateRequest.getRequestId());
             }

             log.info("Starting re-rate process for request: {}", reRateRequest.getRequestId());
             // Process records in pages to avoid memory issues
             int offset = 0;
             AtomicBoolean hasMore = new AtomicBoolean(true);

             while (hasMore.get() && !Thread.currentThread().isInterrupted()) {
                 List<RatedRecord> page = fetchRecordsPage(reRateRequest, offset);

                 if (page.isEmpty()) {
                     hasMore.set(false);
                     break;
                 }

                 log.info("Processing page: offset={}, size={}", offset, page.size());

                 // Process records in current page
                 for (RatedRecord record : page) {
                     try {
                         rateRatedRecord(record);
                         totalProcessed++;
                         // Periodic logging
                         if (totalProcessed % 100 == 0) {
                             log.info("Processed {} records for request {}", totalProcessed, reRateRequest.getRequestId());
                         }
                     } catch (Exception e) {
                         log.error("Error processing record {}: {}", record.getRatedRecordId(), e.getMessage());
                     }
                 }
                 offset += PAGE_SIZE;

                 // Check if we got a full page (indicates more data might exist)
                 hasMore.set(page.size() == PAGE_SIZE);

                 // Small delay to prevent overwhelming the database
                 if (hasMore.get()) {
                     Thread.sleep(100);
                 }
             }

             long duration = System.currentTimeMillis() - startTime;
             log.info("Completed re-rate request {}: processed {} records in {} ms", reRateRequest.getRequestId(), totalProcessed, duration);

             reRateRequestService.editReRateStatus(reRateRequest.getRequestId(), "COMPLETED");
         } catch (InterruptedException e) {
             log.warn("Re-rate process interrupted for request: {}", reRateRequest.getRequestId());Thread.currentThread().interrupt();
             reRateRequestService.editReRateStatus(reRateRequest.getRequestId(), "INTERRUPTED");
         } catch (Exception e) {
             log.error("Failed re-rate process for request {}: {}", reRateRequest.getRequestId(), e.getMessage(), e);
             reRateRequestService.editReRateStatus(reRateRequest.getRequestId(), "FAILED");
         }
    }

        /**
         * Fetch records with pagination
         */
        private List<RatedRecord> fetchRecordsPage(ReRateRequest request, int offset) {
            StringBuilder sql = new StringBuilder(request.getFetchQuery());

            // Build dynamic conditions
            List<RequestParameters> requestParameters = RegistryUtils.convertParameterStringToJson(request.getRequestParameters()); // Suppose this is list of your field/value pairs
            List<Object> params = new ArrayList<>();

            if(!requestParameters.isEmpty()) {
                for (RequestParameters requestParam : requestParameters) {
                    sql.append(" AND ").append(requestParam.getParameterField()).append(" = ?");
                    params.add(requestParam.getParameterValue());
                }
            }
            // Append pagination
            sql.append(" LIMIT ? OFFSET ?");
            params.add(ReRatePollingScheduler.PAGE_SIZE);
            params.add(offset);

            return jdbcTemplate.query(sql.toString(), params.toArray(), (rs, rowNum) -> {
                RatedRecord rec = new RatedRecord();
                rec.setRatedRecordId(rs.getLong("rated_record_id"));
                rec.setAaaRecordId(rs.getLong("aaa_record_id"));
                rec.setSessionId(rs.getString("session_id"));
                rec.setCustomerId(rs.getInt("customer_id"));
                rec.setUsername(rs.getString("username"));
                rec.setNasIp(rs.getString("nas_ip"));
                rec.setTotalDataUsageBytes(rs.getBigDecimal("total_data_usage_bytes"));
                rec.setSessionStartTime(request.getStartDate() != null? request.getStartDate(): rs.getObject("session_start_time", LocalDateTime.class));
                rec.setSessionEndTime(request.getEndDate() != null? request.getEndDate(): rs.getObject("session_end_time", LocalDateTime.class));
                rec.setSessionDurationSeconds(rs.getLong("session_duration_seconds"));
                rec.setServiceType(rs.getString("service_type"));
                rec.setPostpaidPlanId(rs.getObject("postpaid_plan_id", Integer.class));
                rec.setPostpaidPlanName(rs.getString("postpaid_plan_name"));
                rec.setPlanGroup(rs.getString("plan_group"));
                rec.setPlanType(rs.getString("plan_type"));
                rec.setRatePackageId(rs.getObject("rate_package_id", Long.class));
                rec.setRatePackageName(rs.getString("rate_package_name"));
                rec.setRatePackageGroupId(rs.getObject("rate_package_group_id", Long.class));
                rec.setRatePackageGroupName(rs.getString("rate_package_group_name"));
                rec.setRatePerUnit(rs.getBigDecimal("rate_per_unit"));
                rec.setRateUnit(rs.getString("rate_unit"));
                rec.setRoundingMode(rs.getString("rounding_mode"));
//                rec.setBaseCharge(rs.getBigDecimal("base_charge"));
                rec.setOverageCharge(rs.getBigDecimal("overage_charge"));
                rec.setTotalCharge(rs.getBigDecimal("total_charge"));
                rec.setTaxAmount(rs.getBigDecimal("tax_amount"));
//                rec.setFinalAmount(rs.getBigDecimal("final_amount"));
                rec.setIncludedQuotaMB(rs.getBigDecimal("included_quota_mb"));
                rec.setIncludedQuotaGB(rs.getBigDecimal("included_quota_gb"));
                rec.setUsagePercentage(rs.getBigDecimal("usage_percentage"));
                rec.setRatingStatus(rs.getString("rating_status"));
                rec.setRatingErrorMessage(rs.getString("rating_error_message"));
                rec.setRatingDate(rs.getObject("rating_date", LocalDateTime.class));
                rec.setRatedBy(rs.getString("rated_by"));
                rec.setCreatedDate(rs.getObject("created_date", LocalDateTime.class));
                rec.setModifiedDate(rs.getObject("modified_date", LocalDateTime.class));
                rec.setOverageUsageTimeInSeconds(rs.getString("overage_usage_time_seconds"));
                rec.setReRateRequestId(request.getRequestId());
                rec.setReRateStatus(RatingConstants.NEW);
                return rec;
            });
        }

        /**
         * Rate individual record
         */
        private void rateRatedRecord(RatedRecord record) {
            RatedRecord ratedRecord = ratedRecordRepository.findById(record.getRatedRecordId())
                    .orElseThrow(() -> new RuntimeException("Rated Record not found"));
            ratedRecord.setReRateRequestId(record.getReRateRequestId());
            try {
                Optional<PostpaidPlan> planOpt = postpaidPlanRepo.findById(
                        ratedRecord.getPostpaidPlanId());

                if (!planOpt.isPresent()) {
                    log.error("Postpaid plan not found for ID: {}",
                            ratedRecord.getPostpaidPlanId());
                    return;
                }

                CopyOnWriteArrayList<RegexRatePackageMapping> mappings =
                        ratePackageGroupMappingRegistry.getRatePackageMappingsByGroupId(
                                planOpt.get().getPackageGroupId());

                if (mappings == null || mappings.isEmpty()) {
                    log.error("No rate package mapping found for group ID: {}",
                            planOpt.get().getPackageGroupId());
                    return;
                }

                RatePackage ratePackage = mappings.parallelStream()
                        .filter(m -> m.matches(ratedRecord))
                        .map(RegexRatePackageMapping::getRatePackage)
                        .filter(pkg -> pkg != null && !pkg.getIsDeleted())
                        .reduce((first, second) -> second)
                        .orElse(null);

                if (ratePackage == null) {
                    log.error("No matching rate package for NAS IP: {}",
                            ratedRecord.getNasIp());
                    return;
                }

                RatingResult result = ratingEngineService.calculateCharges(
                        ratedRecord, ratePackage, planOpt.get());

                if (result == null) {
                    log.error("Failed to calculate charges for record: {}",
                            ratedRecord.getRatedRecordId());
                    return;
                }

                com.telco_ocs.OCS.ratingengine.model.RatedRecord reRateRecord = EntityMapper.createReRateRecord(ratedRecord,planOpt.get(), ratePackage, result);

                ratedRecordRepository.save(reRateRecord);
            } catch (Exception e) {
                log.error("Error rating record {}: {}",
                        ratedRecord.getRatedRecordId(), e.getMessage(), e);
            }
        }

        @PreDestroy
        public void shutdown() {
            log.info("Shutting down ReRate scheduler...");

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

            log.info("ReRate scheduler shutdown complete");
        }
}
