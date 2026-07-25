package com.telco_ocs.OCS.ratingengine.enging;

import com.telco_ocs.OCS.kafka.KafkaConstant;
import com.telco_ocs.OCS.kafka.KafkaMessageData;
import com.telco_ocs.OCS.ratingengine.dto.AAARecordMessage;
import com.telco_ocs.OCS.ratingengine.enging.req.AAARecordMapper;
import com.telco_ocs.OCS.ratingengine.enging.req.RadiusCdrRecord;
import com.telco_ocs.OCS.ratingengine.utils.LocalDateTimeAdapter;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Service
@Slf4j
public class AAARecordKafkaConsumer {

    @Autowired
    private RatingEngineService ratingEngineService;

    @Autowired
    private Gson gson;

    @Value("${kafka.consumer.concurrent.threads:4}")
    private int concurrentThreads;

    @Value("${kafka.consumer.batch.size:50}")
    private int batchSize;

    @Value("${kafka.consumer.max.poll.records:100}")
    private int maxPollRecords;

    // Thread pool for batch parallel processing
    private final ExecutorService batchThreadPool = Executors.newFixedThreadPool(8);

    // Statistics tracking
    private final AtomicLong processedRecords = new AtomicLong(0);
    private final AtomicLong errorRecords = new AtomicLong(0);
    private final AtomicLong totalProcessingTime = new AtomicLong(0);
    private final AtomicLong acknowledgedRecords = new AtomicLong(0);
    private final AtomicLong acknowledgmentErrors = new AtomicLong(0);

    /**
     * Kafka consumer for AAA records with concurrent processing
     * Listens to the AAA records topic and processes them concurrently
     */
    @KafkaListener(
            topics = KafkaConstant.KAFKA_RADIUS_TOPIC,
            groupId = "${kafka.consumer.group.aaa.records:aaa-rating-engine-group}",
            containerFactory = "radiusKafkaListenerContainerFactory"
    )
    public void consumeAAARecord(
            @Payload KafkaMessageData message,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION_ID) int partition,
            @Header(KafkaHeaders.OFFSET) long offset,
            Acknowledgment ack) {
        
        long startTime = System.currentTimeMillis();
        if (message.getEventType().equals("ACCT_CDR") && message.getDataType().equals("HashMap")) {
            try {
                Map mapData = (Map) message.getData();
                ObjectMapper mapper = new ObjectMapper();
                String data = mapper.writeValueAsString(mapData);
                log.debug("Received AAA record from topic: {}, partition: {}, offset: {}", topic, partition, offset);
                log.trace("Raw message: {}", message);
                // Parse the message
                AAARecordMessage aaaRecordMessage = parseAAARecordMessage(data);
                if (aaaRecordMessage == null) {
                    log.error("Failed to parse AAA record message");
                    errorRecords.incrementAndGet();
                    return;
                }

                // Process the AAA record directly
                try {
                    processAAARecord(aaaRecordMessage, startTime);
                    // Acknowledge the message after successful processing
                    safeAcknowledge(ack, topic, partition, offset);
                } catch (Exception e) {
                    log.error("Error during individual record processing: {}", e.getMessage(), e);
                    // Don't acknowledge on error - message will be retried
                }

            } catch (Exception e) {
                log.error("Error processing AAA record message: {}", e.getMessage(), e);
                errorRecords.incrementAndGet();
                // Don't acknowledge on error - message will be retried
            }
        }
    }

    /**
     * Batch consumer for AAA records - processes multiple records at once
     */
    @KafkaListener(
            topics = "${kafka.topic.aaa.records.batch:aaa-records-batch}",
            groupId = "${kafka.consumer.group.aaa.records.batch:aaa-rating-engine-batch-group}",
            containerFactory = "kafkaBatchListenerContainerFactory",
            concurrency = "${kafka.consumer.batch.concurrent.threads:2}"
    )
    public void consumeAAARecordBatch(
            @Payload List<String> messages,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION_ID) int partition,
            @Header(KafkaHeaders.OFFSET) long offset,
            Acknowledgment ack) {

        long startTime = System.currentTimeMillis();

        try {
            log.info("Received batch of {} AAA records from topic: {}, partition: {}, offset: {}",
                    messages.size(), topic, partition, offset);

            // Parse all messages in parallel
            List<AAARecordMessage> validMessages = messages.parallelStream()
                    .map(this::parseAAARecordMessage)
                    .filter(msg -> msg != null)
                    .collect(Collectors.toList());

            log.info("Successfully parsed {} out of {} messages", validMessages.size(), messages.size());

            // Process all valid messages in parallel
            List<CompletableFuture<Void>> futures = validMessages.stream()
                    .map(msg -> CompletableFuture.runAsync(() ->
                            processAAARecord(msg, startTime), batchThreadPool))
                    .collect(Collectors.toList());

            // Wait for all processing to complete
            try {
                CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
            } catch (Exception e) {
                log.error("Error during batch processing: {}", e.getMessage(), e);
                throw e; // Re-throw to prevent acknowledgment
            }

            long processingTime = System.currentTimeMillis() - startTime;
            log.info("Batch processing completed successfully in {} ms for {} records", processingTime, validMessages.size());

            // Acknowledge the batch after successful processing
            safeAcknowledge(ack, topic, partition, offset);

        } catch (Exception e) {
            log.error("Error processing AAA record batch: {}", e.getMessage(), e);
            errorRecords.addAndGet(messages.size());
            // Don't acknowledge on error - batch will be retried
        }
    }

    /**
     * Process AAA record directly
     */
    public void processAAARecord(AAARecordMessage aaaRecordMessage, long startTime) {
        try {
            // Process the AAA record
            ratingEngineService.processAAARecord(aaaRecordMessage);

            // Update statistics
            processedRecords.incrementAndGet();
            long processingTime = System.currentTimeMillis() - startTime;
            totalProcessingTime.addAndGet(processingTime);

            log.debug("Successfully processed AAA record for customer: {} in {} ms",
                    aaaRecordMessage.getCustomerId(), processingTime);

        } catch (Exception e) {
            log.error("Error processing AAA record: {}", e.getMessage(), e);
            errorRecords.incrementAndGet();
            throw e; // Re-throw to propagate error
        }
    }

    public static Gson buildGson() {
        return new GsonBuilder()
                .registerTypeAdapter(LocalDateTime.class, new LocalDateTimeAdapter())
                .create();
    }


    /**
     * Parse AAA record message from JSON string
     */
    private AAARecordMessage parseAAARecordMessage(String message) {
        try {

            RadiusCdrRecord radiusCdrRecord = buildGson().fromJson(message, RadiusCdrRecord.class);

            AAARecordMessage aaaRecordMessage = AAARecordMapper.fromRadiusCdr(radiusCdrRecord);

            // Validate the parsed message
            if (!aaaRecordMessage.isValid()) {
                log.error("Invalid AAA record message: {}", aaaRecordMessage.getValidationErrorMessage());
                return null;
            }

            return aaaRecordMessage;

        } catch (Exception e) {
            log.error("Error parsing AAA record message: {}", e.getMessage(), e);
            return null;
        }
    }

    // Removed error handler method as we handle errors manually in our consumer methods

    /**
     * Safely acknowledge a message with error handling
     */
    private void safeAcknowledge(Acknowledgment ack, String topic, int partition, long offset) {
        try {
            ack.acknowledge();
            acknowledgedRecords.incrementAndGet();
            log.debug("Successfully acknowledged message from topic: {}, partition: {}, offset: {}",
                    topic, partition, offset);
        } catch (Exception e) {
            acknowledgmentErrors.incrementAndGet();
            log.error("Failed to acknowledge message from topic: {}, partition: {}, offset: {}: {}",
                    topic, partition, offset, e.getMessage(), e);
        }
    }

    /**
     * Get processing statistics
     */
    public ProcessingStatistics getProcessingStatistics() {
        long totalProcessed = processedRecords.get();
        long totalErrors = errorRecords.get();
        long totalTime = totalProcessingTime.get();

        double avgProcessingTime = totalProcessed > 0 ? (double) totalTime / totalProcessed : 0;
        double successRate = totalProcessed > 0 ? (double) (totalProcessed - totalErrors) / totalProcessed * 100 : 0;

        return new ProcessingStatistics(
                totalProcessed,
                totalErrors,
                avgProcessingTime,
                successRate,
                concurrentThreads,
                batchSize,
                acknowledgedRecords.get(),
                acknowledgmentErrors.get()
        );
    }

    /**
     * Reset processing statistics
     */
    public void resetStatistics() {
        processedRecords.set(0);
        errorRecords.set(0);
        totalProcessingTime.set(0);
        acknowledgedRecords.set(0);
        acknowledgmentErrors.set(0);
        log.info("Processing statistics reset");
    }

    /**
     * Shutdown batch thread pool gracefully
     */
    public void shutdown() {
        if (batchThreadPool != null && !batchThreadPool.isShutdown()) {
            batchThreadPool.shutdown();
            log.info("Batch thread pool shutdown initiated");
        }
    }


    /**
     * Inner class for processing statistics
     */
    public static class ProcessingStatistics {
        private final long totalProcessed;
        private final long totalErrors;
        private final double avgProcessingTime;
        private final double successRate;
        private final int concurrentThreads;
        private final int batchSize;
        private final long acknowledgedRecords;
        private final long acknowledgmentErrors;

        public ProcessingStatistics(long totalProcessed, long totalErrors, double avgProcessingTime,
                                    double successRate, int concurrentThreads, int batchSize,
                                    long acknowledgedRecords, long acknowledgmentErrors) {
            this.totalProcessed = totalProcessed;
            this.totalErrors = totalErrors;
            this.avgProcessingTime = avgProcessingTime;
            this.successRate = successRate;
            this.concurrentThreads = concurrentThreads;
            this.batchSize = batchSize;
            this.acknowledgedRecords = acknowledgedRecords;
            this.acknowledgmentErrors = acknowledgmentErrors;
        }

        // Getters
        public long getTotalProcessed() {
            return totalProcessed;
        }

        public long getTotalErrors() {
            return totalErrors;
        }

        public double getAvgProcessingTime() {
            return avgProcessingTime;
        }

        public double getSuccessRate() {
            return successRate;
        }

        public int getConcurrentThreads() {
            return concurrentThreads;
        }

        public int getBatchSize() {
            return batchSize;
        }

        public long getAcknowledgedRecords() {
            return acknowledgedRecords;
        }

        public long getAcknowledgmentErrors() {
            return acknowledgmentErrors;
        }
    }

    public void consumeAAARecord1(String message) {

        long startTime = System.currentTimeMillis();

        try {
//            log.debug("Received AAA record from topic: {}, partition: {}, offset: {}", topic, partition, offset);
            log.trace("Raw message: {}", message);

            // Parse the message
            AAARecordMessage aaaRecordMessage = parseAAARecordMessage(message);
            if (aaaRecordMessage == null) {
                log.error("Failed to parse AAA record message");
                errorRecords.incrementAndGet();
                return;
            }

            // Process the AAA record directly
            try {
                processAAARecord(aaaRecordMessage, startTime);
                // Acknowledge the message after successful processing
//                safeAcknowledge(ack, topic, partition, offset);
            } catch (Exception e) {
                log.error("Error during individual record processing: {}", e.getMessage(), e);
                // Don't acknowledge on error - message will be retried
            }

        } catch (Exception e) {
            log.error("Error processing AAA record message: {}", e.getMessage(), e);
            errorRecords.incrementAndGet();
            // Don't acknowledge on error - message will be retried
        }
    }


}
