package com.telco_ocs.OCS.ratingengine.model;

import com.telco_ocs.OCS.ratingengine.utils.AbstractRate;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "tblt_error_rated_record")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ErrorRatedRecord extends AbstractRate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JoinColumn(name = "error_rated_record_id")
    private Long errorRatedRecordId;

    // ========== Core Identification ==========
    @Column(name = "aaa_record_id", nullable = false, unique = true)
    private Long aaaRecordId;

    @Column(name = "cpr_id", nullable = false)
    private String cprId;

    @Column(name = "session_id", nullable = false, length = 100)
    private String sessionId;

    @Column(name = "customer_id", nullable = false)
    private Integer customerId;

    @Column(name = "username", nullable = false, length = 100)
    private String username;

    @Column(name = "nas_ip", nullable = false, length = 45)
    private String nasIp;

    // ========== Session Data ==========
    @Column(name = "total_data_usage_bytes", nullable = false, precision = 20, scale = 2)
    private BigDecimal totalDataUsageBytes;

    @Column(name = "session_start_time", nullable = false)
    private LocalDateTime sessionStartTime;

    @Column(name = "session_end_time", nullable = false)
    private LocalDateTime sessionEndTime;

    @Column(name = "session_duration_seconds")
    private Long sessionDurationSeconds;

    @Column(name = "service_type", length = 50)
    private String serviceType;

    // ========== Usage Information ==========

    @Column(name = "overage_usage_time_seconds", length = 15)
    private String overageUsageTimeInSeconds;

    // ========== ERROR Specific Information ==========
    @Column(name = "error_message", columnDefinition = "TEXT", nullable = false)
    private String errorMessage;

    @Column(name = "error_rated_date", nullable = false)
    private LocalDateTime errorRatedDate;

    // ========== Audit Trail ==========
    @Column(name = "created_date", nullable = false)
    private LocalDateTime createdDate = LocalDateTime.now();

    @Column(name = "modified_date")
    private LocalDateTime modifiedDate = LocalDateTime.now();

    @Column(name = "status")
    private String status;

    // ========== Optimistic Locking ==========
    @Version
    @Column(name = "version")
    private Long version;

    @PreUpdate
    public void preUpdate() {
        this.modifiedDate = LocalDateTime.now();
    }

    // ========== AbstractRate Methods ==========
    @Override
    public String getAcctInputGigawords() {
        return null;
    }

    @Override
    public String getAcctSessionTime() {
        return this.overageUsageTimeInSeconds;
    }

    @Override
    public String getAcctOutputGigawords() {
        return null;
    }

    @Override
    public void setTotalDataUsageBytes(BigDecimal totalDataUsageBytes) {
        this.totalDataUsageBytes = totalDataUsageBytes;
    }
}
