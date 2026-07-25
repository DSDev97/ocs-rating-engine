package com.telco_ocs.OCS.ratingengine.controller;

import com.telco_ocs.OCS.Constants.UrlConstants;
import com.telco_ocs.OCS.ratingengine.config.RatingEngineConfig;
import com.telco_ocs.OCS.ratingengine.repos.AAARecordRepository;
import com.telco_ocs.OCS.ratingengine.repos.RatedRecordRepository;
import com.telco_ocs.OCS.ratingengine.enging.AAARecordKafkaConsumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Controller for monitoring and managing the Rating Engine
 */
@RestController
@RequestMapping(path= UrlConstants.BASE_API_URL+"/api/rating-engine")
@Slf4j
public class RatingEngineController {

    @Autowired
    private AAARecordRepository aaaRecordRepository;

    @Autowired
    private RatedRecordRepository ratedRecordRepository;

    @Autowired
    private AAARecordKafkaConsumer aaaRecordKafkaConsumer;

    /**
     * Get rating engine status and statistics
     */
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getRatingEngineStatus() {
        try {
            Map<String, Object> status = new HashMap<>();
            
            // Basic info
            status.put("engineName", RatingEngineConfig.RATING_ENGINE_NAME);
            status.put("version", RatingEngineConfig.RATING_ENGINE_VERSION);
            status.put("status", "RUNNING");
            status.put("timestamp", LocalDateTime.now());

            // Statistics
            Long pendingRecords = aaaRecordRepository.countByProcessingStatus("PENDING");
            Long processingRecords = aaaRecordRepository.countByProcessingStatus("PROCESSING");
            Long ratedRecords = aaaRecordRepository.countByProcessingStatus("RATED");
            Long errorRecords = aaaRecordRepository.countByProcessingStatus("ERROR");
            Long totalRatedRecords = ratedRecordRepository.countByRatingStatus("RATED");
            Long totalErrorRecords = ratedRecordRepository.countByRatingStatus("ERROR");

            status.put("pendingRecords", pendingRecords);
            status.put("processingRecords", processingRecords);
            status.put("ratedRecords", ratedRecords);
            status.put("errorRecords", errorRecords);
            status.put("totalRatedRecords", totalRatedRecords);
            status.put("totalErrorRecords", totalErrorRecords);

            // Add concurrent processing statistics
            AAARecordKafkaConsumer.ProcessingStatistics processingStats = aaaRecordKafkaConsumer.getProcessingStatistics();
            status.put("concurrentProcessing", processingStats);
            status.put("avgProcessingTimeMs", processingStats.getAvgProcessingTime());
            status.put("successRate", processingStats.getSuccessRate());

            return ResponseEntity.ok(status);

        } catch (Exception e) {
            log.error("Error getting rating engine status: {}", e.getMessage(), e);
            Map<String, Object> error = new HashMap<>();
            error.put("error", "Failed to get rating engine status");
            error.put("message", e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }

    /**
     * Get customer rating statistics
     */
    @GetMapping("/customer/{customerId}/statistics")
    public ResponseEntity<Map<String, Object>> getCustomerStatistics(@PathVariable Integer customerId) {
        try {
            Map<String, Object> statistics = new HashMap<>();
            
            LocalDateTime startDate = LocalDateTime.now().minusDays(30); // Last 30 days
            LocalDateTime endDate = LocalDateTime.now();

            // Get total charges for customer
            BigDecimal totalCharges = ratedRecordRepository.getTotalChargesForCustomer(customerId, startDate, endDate);
//            BigDecimal totalDataUsage = ratedRecordRepository.getTotalDataUsageForCustomer(customerId, startDate, endDate);

            BigDecimal totalDataUsage = BigDecimal.valueOf(0);
            statistics.put("customerId", customerId);
            statistics.put("period", "Last 30 days");
            statistics.put("startDate", startDate);
            statistics.put("endDate", endDate);
            statistics.put("totalCharges", totalCharges != null ? totalCharges : BigDecimal.ZERO);
            statistics.put("totalDataUsageGB", totalDataUsage != null ? totalDataUsage : BigDecimal.ZERO);

            return ResponseEntity.ok(statistics);

        } catch (Exception e) {
            log.error("Error getting customer statistics for customer {}: {}", customerId, e.getMessage(), e);
            Map<String, Object> error = new HashMap<>();
            error.put("error", "Failed to get customer statistics");
            error.put("message", e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }

    /**
     * Get rating engine health check
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> getHealthCheck() {
        try {
            Map<String, Object> health = new HashMap<>();
            
            health.put("status", "UP");
            health.put("engine", RatingEngineConfig.getRatingEngineInfo());
            health.put("timestamp", LocalDateTime.now());
            health.put("database", "UP");
            health.put("kafka", "UP");

            return ResponseEntity.ok(health);

        } catch (Exception e) {
            log.error("Error in health check: {}", e.getMessage(), e);
            Map<String, Object> health = new HashMap<>();
            health.put("status", "DOWN");
            health.put("error", e.getMessage());
            health.put("timestamp", LocalDateTime.now());
            return ResponseEntity.status(503).body(health);
        }
    }

    /**
     * Get concurrent processing statistics
     */
    @GetMapping("/concurrent-stats")
    public ResponseEntity<Map<String, Object>> getConcurrentProcessingStats() {
        try {
            AAARecordKafkaConsumer.ProcessingStatistics stats = aaaRecordKafkaConsumer.getProcessingStatistics();
            
            Map<String, Object> response = new HashMap<>();
            response.put("totalProcessed", stats.getTotalProcessed());
            response.put("totalErrors", stats.getTotalErrors());
            response.put("avgProcessingTimeMs", stats.getAvgProcessingTime());
            response.put("successRate", stats.getSuccessRate());
            response.put("concurrentThreads", stats.getConcurrentThreads());
            response.put("batchSize", stats.getBatchSize());
            response.put("acknowledgedRecords", stats.getAcknowledgedRecords());
            response.put("acknowledgmentErrors", stats.getAcknowledgmentErrors());
            response.put("acknowledgmentSuccessRate", 
                stats.getAcknowledgedRecords() > 0 ? 
                (double) (stats.getAcknowledgedRecords() - stats.getAcknowledgmentErrors()) / stats.getAcknowledgedRecords() * 100 : 0);
            response.put("timestamp", LocalDateTime.now());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error getting concurrent processing stats: {}", e.getMessage(), e);
            Map<String, Object> error = new HashMap<>();
            error.put("error", "Failed to get concurrent processing stats");
            error.put("message", e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }

    /**
     * Reset concurrent processing statistics
     */
    @PostMapping("/concurrent-stats/reset")
    public ResponseEntity<Map<String, Object>> resetConcurrentProcessingStats() {
        try {
            aaaRecordKafkaConsumer.resetStatistics();
            
            Map<String, Object> response = new HashMap<>();
            response.put("message", "Concurrent processing statistics reset successfully");
            response.put("timestamp", LocalDateTime.now());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error resetting concurrent processing stats: {}", e.getMessage(), e);
            Map<String, Object> error = new HashMap<>();
            error.put("error", "Failed to reset concurrent processing stats");
            error.put("message", e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }

    /**
     * Get rating engine configuration
     */
    @GetMapping("/config")
    public ResponseEntity<Map<String, Object>> getConfiguration() {
        try {
            Map<String, Object> config = new HashMap<>();
            
            config.put("engineName", RatingEngineConfig.RATING_ENGINE_NAME);
            config.put("version", RatingEngineConfig.RATING_ENGINE_VERSION);
            config.put("maxRetryAttempts", RatingEngineConfig.MAX_RETRY_ATTEMPTS);
            config.put("retryDelayMs", RatingEngineConfig.RETRY_DELAY_MS);
            config.put("batchSize", RatingEngineConfig.BATCH_SIZE);
            config.put("defaultTaxRate", RatingEngineConfig.DEFAULT_TAX_RATE);
            config.put("bytesPerMB", RatingEngineConfig.BYTES_PER_MB);
            config.put("bytesPerGB", RatingEngineConfig.BYTES_PER_GB);
            config.put("mbPerGB", RatingEngineConfig.MB_PER_GB);

            return ResponseEntity.ok(config);

        } catch (Exception e) {
            log.error("Error getting configuration: {}", e.getMessage(), e);
            Map<String, Object> error = new HashMap<>();
            error.put("error", "Failed to get configuration");
            error.put("message", e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }
} 
