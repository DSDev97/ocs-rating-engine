package com.telco_ocs.OCS.ratingengine.dto;

import lombok.Data;

@Data
public class RatedRecordDistributionDTO {

    private Long id;  // Assuming this is a primary key
    private String kafkaTopicName;
    private boolean isEnabled;
    private String key;  // Key for Kafka message, stored as a JSON string
    private String value;  // Value for Kafka message, stored as a JSON string

    // Constructors
    public RatedRecordDistributionDTO() {}

    public RatedRecordDistributionDTO(Long id, String kafkaTopicName, boolean isEnabled, String key, String value) {
        this.id = id;
        this.kafkaTopicName = kafkaTopicName;
        this.isEnabled = isEnabled;
        this.key = key;
        this.value = value;
    }
}
