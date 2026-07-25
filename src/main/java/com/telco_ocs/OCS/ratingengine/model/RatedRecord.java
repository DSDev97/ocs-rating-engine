package com.telco_ocs.OCS.ratingengine.model;

import com.telco_ocs.OCS.ratingengine.constants.RatingConstants;
import com.telco_ocs.OCS.ratingengine.utils.AbstractRate;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "tblt_rated_record")
@Getter
@Setter
@Data
public class RatedRecord extends AbstractRate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "rated_record_id")
    private Long ratedRecordId;

    @Column(name = "aaa_record_id")
    private Long aaaRecordId;

    @Column(name = "session_id", nullable = false, length = 100)
    private String sessionId;

    @Column(name = "customer_id", nullable = false)
    private Integer customerId;

    @Column(name = "username", nullable = false, length = 100)
    private String username;

    @Column(name = "nas_ip", length = 45)
    private String nasIp;

    @Column(name = "total_data_usage_bytes", precision = 20, scale = 2)
    private BigDecimal totalDataUsageBytes;

//    @Column(name = "total_data_usage_mb", nullable = false, precision = 10, scale = 4)
//    private BigDecimal totalDataUsageMB;
//
//    @Column(name = "total_data_usage_gb", nullable = false, precision = 10, scale = 4)
//    private BigDecimal totalDataUsageGB;

    @Column(name = "session_start_time", nullable = false)
    private LocalDateTime sessionStartTime;

    @Column(name = "session_end_time", nullable = false)
    private LocalDateTime sessionEndTime;

    @Column(name = "session_duration_seconds")
    private Long sessionDurationSeconds;

    @Column(name = "service_type", length = 50)
    private String serviceType;

    // Plan Information
    @Column(name = "postpaid_plan_id")
    private Integer postpaidPlanId;

    @Column(name = "postpaid_plan_name", length = 100)
    private String postpaidPlanName;

    @Column(name = "plan_group", length = 100)
    private String planGroup;

    @Column(name = "plan_type", length = 50)
    private String planType;

    // Rate Package Information
    @Column(name = "rate_package_id")
    private Long ratePackageId;

    @Column(name = "rate_package_name", length = 100)
    private String ratePackageName;

    @Column(name = "rate_package_group_id")
    private Long ratePackageGroupId;

    @Column(name = "rate_package_group_name", length = 100)
    private String ratePackageGroupName;

    @Column(name = "rate_per_unit", precision = 10, scale = 4)
    private BigDecimal ratePerUnit;

    @Column(name = "rate_unit", length = 10)
    private String rateUnit; // e.g., "MB", "GB"

    @Column(name = "rounding_mode", length = 20)
    private String roundingMode; // "UPPER", "DEFAULT"

    // Charging Information
//    @Column(name = "base_charge", precision = 10, scale = 4)
//    private BigDecimal baseCharge;

    @Column(name = "overage_charge", precision = 10, scale = 4)
    private BigDecimal overageCharge;

    @Column(name = "total_charge", nullable = false, precision = 10, scale = 4)
    private BigDecimal totalCharge;

    @Column(name = "tax_amount", precision = 10, scale = 4)
    private BigDecimal taxAmount;

//    @Column(name = "final_amount", nullable = false, precision = 10, scale = 4)
//    private BigDecimal finalAmount;

    // Usage Information
    @Column(name = "included_quota_mb", precision = 10, scale = 4)
    private BigDecimal includedQuotaMB;

    @Column(name = "included_quota_gb", precision = 10, scale = 4)
    private BigDecimal includedQuotaGB;

//    @Column(name = "overage_usage_mb", precision = 10, scale = 4)
//    private BigDecimal overageUsageMB;

//    @Column(name = "overage_usage_gb", precision = 10, scale = 4)
//    private BigDecimal overageUsageGB;

    @Column(name = "usage_percentage", precision = 5, scale = 2)
    private BigDecimal usagePercentage;

    // Rating Status
    @Column(name = "rating_status", nullable = false, length = 20)
    private String ratingStatus = "RATED"; // RATED, ERROR, PENDING

    @Column(name = "rating_error_message", columnDefinition = "TEXT")
    private String ratingErrorMessage;

    @Column(name = "rating_date", nullable = false)
    private LocalDateTime ratingDate = LocalDateTime.now();

    @Column(name = "rated_by", length = 50)
    private String ratedBy = "RATING_ENGINE";

    @Column(name = "created_date", nullable = false)
    private LocalDateTime createdDate = LocalDateTime.now();

    @Column(name = "modified_date")
    private LocalDateTime modifiedDate = LocalDateTime.now();

    @Column(name = "overage_usage_time_seconds", length = 15)
    private String overageUsageTimeInSeconds;

    @Column(name = "chargeble_pulses", length = 10)
    private String chargeblePulses;

    @Column(name = "re_rate_request_id")
    private String reRateRequestId;

    @Column(name = "re_rate_status")
    private String reRateStatus = RatingConstants.NEW;

    // Bifurcation tracking - for calls that switch from NON_MONETARY to MONETARY
    @Column(name = "non_monetary_used_seconds")
    private Integer nonMonetaryUsedSeconds = 0;

    @Column(name = "monetary_used_seconds")
    private Integer monetaryUsedSeconds = 0;

    @Column(name = "is_bifurcated_call")
    private Boolean isBifurcatedCall = false;

    @Column(name = "conversion_timestamp")
    private LocalDateTime conversionTimestamp;

    // SMS tracking
    @Column(name = "non_monetary_sms_count")
    private Integer nonMonetarySmsCount = 0;

    @Column(name = "monetary_sms_count")
    private Integer monetarySmsCount = 0;

    @Column(name = "is_refunded")
    private Boolean isRefunded = false;

    @Column(name = "refund_reason", length = 255)
    private String refundReason;

    @Column(name = "refund_timestamp")
    private LocalDateTime refundTimestamp;

    @Version
    @Column(name = "version")
    private Long version;

    @PreUpdate
    public void preUpdate() {
        this.modifiedDate = LocalDateTime.now();
    }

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
