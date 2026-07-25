package com.telco_ocs.OCS.kafka;

import com.telco_ocs.OCS.dto.CustomerWalletUpdateDTO;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.Callback;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

/**
 * Kafka producer service for publishing Customer Wallet Update events
 * Publishes to KAFKA_CUSTOMER_WALLET_TOPIC after successful wallet deduction
 */
@Service
@Slf4j
public class CustomerWalletKafkaProducer {

    private final KafkaProducer<String, CustomerWalletUpdateDTO> kafkaCustomerWalletProducer;

    public CustomerWalletKafkaProducer(
            @Qualifier("kafkaCustomerWalletProducer") KafkaProducer<String, CustomerWalletUpdateDTO> kafkaCustomerWalletProducer) {
        this.kafkaCustomerWalletProducer = kafkaCustomerWalletProducer;
    }

    /**
     * Publish Customer Wallet Update to Kafka topic
     * 
     * @param walletUpdateDTO the wallet update data to publish
     * @return true if message was sent successfully, false otherwise
     */
    public boolean publishWalletUpdate(CustomerWalletUpdateDTO walletUpdateDTO) {
        try {
            String customerId = String.valueOf(walletUpdateDTO.getCustomerId());
            String topic = KafkaConstant.KAFKA_CUSTOMER_WALLET_TOPIC;
            
            // Use customerId as key for partitioning (ensures same customer goes to same partition)
            ProducerRecord<String, CustomerWalletUpdateDTO> record = new ProducerRecord<>(
                    topic, 
                    customerId, 
                    walletUpdateDTO
            );

            kafkaCustomerWalletProducer.send(record, (metadata, exception) -> {
                if (exception != null) {
                    log.error("[KAFKA-WALLET-UPDATE] Failed to publish wallet update for customer: {}, error: {}",
                            customerId, exception.getMessage(), exception);
                    throw new RuntimeException(exception);
                } else {
                    log.info("[KAFKA-WALLET-UPDATE] Successfully published wallet update for customer: {} to topic: {}, partition: {}, offset: {}",
                            customerId, metadata.topic(), metadata.partition(), metadata.offset());
                }
            });

            log.debug("[KAFKA-WALLET-UPDATE] Message queued for customer: {}", customerId);
            return true;
        } catch (Exception e) {
            log.error("[KAFKA-WALLET-UPDATE] Exception while publishing wallet update for customer: {}, error: {}", 
                    walletUpdateDTO.getCustomerId(), e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }
}
