package com.telco_ocs.OCS.kafka;

import com.telco_ocs.OCS.dto.RatedRecordDTO;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.Callback;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

/**
 * Kafka producer service for publishing RatedRecord events
 * Publishes to KAFKA_RATED_RECORD_TOPIC after successful save to database
 */
@Service
@Slf4j
public class RatedRecordKafkaProducer {

    private final KafkaProducer<String, RatedRecordDTO> kafkaRatedRecordProducer;

    public RatedRecordKafkaProducer(
            @Qualifier("kafkaRatedRecordProducer") KafkaProducer<String, RatedRecordDTO> kafkaRatedRecordProducer) {
        this.kafkaRatedRecordProducer = kafkaRatedRecordProducer;
    }

    /**
     * Publish RatedRecord to Kafka topic
     * 
     * @param ratedRecordDTO the rated record data to publish
     * @return true if message was sent successfully, false otherwise
     */
    public boolean publishRatedRecord(RatedRecordDTO ratedRecordDTO) {
        try {
            String sessionId = ratedRecordDTO.getSessionId();
            String topic = KafkaConstant.KAFKA_RATED_RECORD_TOPIC;
            
            // Use sessionId as key for partitioning (ensures same session goes to same partition)
            ProducerRecord<String, RatedRecordDTO> record = new ProducerRecord<>(
                    topic, 
                    sessionId, 
                    ratedRecordDTO
            );

            kafkaRatedRecordProducer.send(record, (metadata, exception) -> {
                if (exception != null) {
                    log.error("[KAFKA-RATED-RECORD] Failed to publish rated record for session: {}, error: {}",
                            sessionId, exception.getMessage(), exception);
                } else {
                    log.info("[KAFKA-RATED-RECORD] Successfully published rated record for session: {} to topic: {}, partition: {}, offset: {}",
                            sessionId, metadata.topic(), metadata.partition(), metadata.offset());
                }
            });

            log.debug("[KAFKA-RATED-RECORD] Message queued for session: {}", sessionId);
            return true;

        } catch (Exception e) {
            log.error("[KAFKA-RATED-RECORD] Exception while publishing rated record for session: {}, error: {}", 
                    ratedRecordDTO.getSessionId(), e.getMessage(), e);
            return false;
        }
    }
}
