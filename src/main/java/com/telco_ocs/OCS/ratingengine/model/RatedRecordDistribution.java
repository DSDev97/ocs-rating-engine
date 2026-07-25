package com.telco_ocs.OCS.ratingengine.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

@Entity
@Table(name = "tblm_rated_record_distribution")
@Data
public class RatedRecordDistribution {

    @Id
    @Column(name = "id")
    private Long id;  // Assuming this is a primary key

    @Column(name = "kafka_topic_name")
    private String kafkaTopicName;

    @Column(name = "is_enabled")
    private boolean isEnabled;

    @Column(name = "kafka_key", columnDefinition = "TEXT")
    private String key;  // Key for Kafka message, stored as a JSON string

    @Column(name = "kafka_value", columnDefinition = "TEXT")
    private String value;  // Value for Kafka message, stored as a JSON string

    @Column(name = "is_deleted", columnDefinition = "Boolean default false", nullable = false)
    private Boolean isDeleted = false;

    // Constructors
    public RatedRecordDistribution() {
    }

    public RatedRecordDistribution(Long id, String kafkaTopicName, boolean isEnabled, Object key, Object value) throws Exception {
        this.id = id;
        this.kafkaTopicName = kafkaTopicName;
        this.isEnabled = isEnabled;
        this.key = toJson(key);  // Serialize key to JSON string
        this.value = toJson(value);  // Serialize value to JSON string
    }

    // Convert Object to JSON string
    private String toJson(Object obj) throws Exception {
        if (obj == null) return null;
        ObjectMapper mapper = new ObjectMapper();
        return mapper.writeValueAsString(obj);
    }

    @Override
    public String toString() {
        return "RatedRecordDistribution{" +
                "id=" + id +
                ", kafkaTopicName='" + kafkaTopicName + '\'' +
                ", isEnabled=" + isEnabled +
                ", key='" + key + '\'' +
                ", value='" + value + '\'' +
                '}';
    }
}
