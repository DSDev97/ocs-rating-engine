package com.telco_ocs.OCS.ratingengine.config;

import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;

import java.util.HashMap;
import java.util.Map;

/**
 * Kafka batch listener configuration for concurrent processing
 */
@Configuration
@Slf4j
public class KafkaBatchConfig {

    @Value("${spring.kafka.bootstrap-servers:localhost:9092}")
    private String bootstrapServers;

    @Value("${kafka.consumer.batch.max.poll.records:100}")
    private int maxPollRecords;

    @Value("${kafka.consumer.batch.fetch.min.bytes:1024}")
    private int fetchMinBytes;

    @Value("${kafka.consumer.batch.fetch.max.wait.ms:500}")
    private int fetchMaxWaitMs;

    @Value("${kafka.consumer.batch.session.timeout.ms:30000}")
    private int sessionTimeoutMs;

    @Value("${kafka.consumer.batch.heartbeat.interval.ms:3000}")
    private int heartbeatIntervalMs;

    @Value("${kafka.consumer.batch.auto.offset.reset:earliest}")
    private String autoOffsetReset;

    @Value("${kafka.consumer.batch.enable.auto.commit:false}")
    private boolean enableAutoCommit;

    @Value("${kafka.consumer.batch.auto.commit.interval.ms:1000}")
    private int autoCommitIntervalMs;

    /**
     * Consumer factory for batch processing
     */
    @Bean
    public ConsumerFactory<String, String> batchConsumerFactory() {
        Map<String, Object> props = new HashMap<>();
        
        // Basic configuration
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        
        // Batch processing configuration
        props.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, maxPollRecords);
        props.put(ConsumerConfig.FETCH_MIN_BYTES_CONFIG, fetchMinBytes);
        props.put(ConsumerConfig.FETCH_MAX_WAIT_MS_CONFIG, fetchMaxWaitMs);
        
        // Session and heartbeat configuration
        props.put(ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG, sessionTimeoutMs);
        props.put(ConsumerConfig.HEARTBEAT_INTERVAL_MS_CONFIG, heartbeatIntervalMs);
        
        // Offset configuration
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, autoOffsetReset);
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, enableAutoCommit);
        props.put(ConsumerConfig.AUTO_COMMIT_INTERVAL_MS_CONFIG, autoCommitIntervalMs);
        
        // Performance tuning
        props.put(ConsumerConfig.MAX_POLL_INTERVAL_MS_CONFIG, 300000); // 5 minutes
        props.put(ConsumerConfig.RECEIVE_BUFFER_CONFIG, 65536);
        props.put(ConsumerConfig.SEND_BUFFER_CONFIG, 131072);
        
        // Error handling
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ErrorHandlingDeserializer.class);
        props.put(ErrorHandlingDeserializer.VALUE_DESERIALIZER_CLASS, StringDeserializer.class.getName());
        
        log.info("Batch Consumer Factory configured with maxPollRecords={}, fetchMinBytes={}, fetchMaxWaitMs={}", 
                maxPollRecords, fetchMinBytes, fetchMaxWaitMs);
        
        return new DefaultKafkaConsumerFactory<>(props);
    }

    /**
     * Batch listener container factory
     */
    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> kafkaBatchListenerContainerFactory() {
        ConcurrentKafkaListenerContainerFactory<String, String> factory = new ConcurrentKafkaListenerContainerFactory<>();
        
        // Set consumer factory
        factory.setConsumerFactory(batchConsumerFactory());
        
        // Enable batch listening
        factory.setBatchListener(true);
        
        // Set concurrency
        factory.setConcurrency(2); // 2 concurrent consumers for batch processing
        
        // Container properties
        ContainerProperties containerProperties = factory.getContainerProperties();
        containerProperties.setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        containerProperties.setSyncCommits(true);
        containerProperties.setPollTimeout(3000); // 3 seconds poll timeout
        
        // Error handling - use default error handler
        factory.setCommonErrorHandler(new org.springframework.kafka.listener.DefaultErrorHandler());
        
        log.info("Batch Listener Container Factory configured with concurrency=2, batchListener=true");
        
        return factory;
    }

    /**
     * Consumer factory for individual record processing
     */
    @Bean
    public ConsumerFactory<String, String> individualConsumerFactory() {
        Map<String, Object> props = new HashMap<>();
        
        // Basic configuration
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        
        // Individual record processing configuration
        props.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 1); // Process one record at a time
        props.put(ConsumerConfig.FETCH_MIN_BYTES_CONFIG, 1);
        props.put(ConsumerConfig.FETCH_MAX_WAIT_MS_CONFIG, 100);
        
        // Session and heartbeat configuration
        props.put(ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG, sessionTimeoutMs);
        props.put(ConsumerConfig.HEARTBEAT_INTERVAL_MS_CONFIG, heartbeatIntervalMs);
        
        // Offset configuration
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, autoOffsetReset);
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, enableAutoCommit);
        props.put(ConsumerConfig.AUTO_COMMIT_INTERVAL_MS_CONFIG, autoCommitIntervalMs);
        
        // Performance tuning
        props.put(ConsumerConfig.MAX_POLL_INTERVAL_MS_CONFIG, 300000); // 5 minutes
        props.put(ConsumerConfig.RECEIVE_BUFFER_CONFIG, 65536);
        props.put(ConsumerConfig.SEND_BUFFER_CONFIG, 131072);
        
        // Error handling
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ErrorHandlingDeserializer.class);
        props.put(ErrorHandlingDeserializer.VALUE_DESERIALIZER_CLASS, StringDeserializer.class.getName());
        
        log.info("Individual Consumer Factory configured for single record processing");
        
        return new DefaultKafkaConsumerFactory<>(props);
    }

    /**
     * Individual listener container factory
     */
    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> ratingEngineKafkaListenerContainerFactory() {
        ConcurrentKafkaListenerContainerFactory<String, String> factory = new ConcurrentKafkaListenerContainerFactory<>();
        
        // Set consumer factory
        factory.setConsumerFactory(individualConsumerFactory());
        
        // Disable batch listening for individual records
        factory.setBatchListener(false);
        
        // Set concurrency for individual processing
        factory.setConcurrency(4); // 4 concurrent consumers for individual processing
        
        // Container properties
        ContainerProperties containerProperties = factory.getContainerProperties();
        containerProperties.setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        containerProperties.setSyncCommits(true);
        containerProperties.setPollTimeout(3000); // 3 seconds poll timeout
        
        // Error handling - use default error handler
        factory.setCommonErrorHandler(new org.springframework.kafka.listener.DefaultErrorHandler());
        
        log.info("Individual Listener Container Factory configured with concurrency=4, batchListener=false");
        
        return factory;
    }
} 
