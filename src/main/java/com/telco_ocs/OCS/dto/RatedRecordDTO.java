package com.telco_ocs.OCS.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * DTO for RatedRecord entity - used for Kafka messaging
 * Contains all fields from tblt_rated_record table
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RatedRecordDTO implements Serializable {
    
    private static final long serialVersionUID = 1L;

    // Primary Key
    private Long ratedRecordId;

    // AAA Record Reference
    private Long aaaRecordId;

    // Session Information
    private String sessionId;
    private Integer customerId;
    private String username;
    private String nasIp;

    // Data Usage (if applicable)
    private BigDecimal totalDataUsageBytes;

    // Session Timing
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime sessionStartTime;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime sessionEndTime;
    
    private Long sessionDurationSeconds;

    // Service Type
    private String serviceType;

    // Plan Information
    private Integer postpaidPlanId;
    private String postpaidPlanName;
    private String planGroup;
    private String planType;

    // Rate Package Information
    private Long ratePackageId;
    private String ratePackageName;
    private Long ratePackageGroupId;
    private String ratePackageGroupName;
    private BigDecimal ratePerUnit;
    private String rateUnit; // e.g., "MB", "GB", "SECONDS"
    private String roundingMode; // "UPPER", "DEFAULT"

    // Charging Information
    private BigDecimal overageCharge;
    private BigDecimal totalCharge;
    private BigDecimal taxAmount;

    // Usage Information
    private BigDecimal includedQuotaMB;
    private BigDecimal includedQuotaGB;
    private BigDecimal usagePercentage;

    // Rating Status
    private String ratingStatus; // RATED, ERROR, PENDING
    private String ratingErrorMessage;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime ratingDate;
    
    private String ratedBy;

    // Timestamps
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdDate;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime modifiedDate;

    // Voice-specific fields
    private String overageUsageTimeInSeconds;
    private String chargeblePulses;

    // Re-rating fields
    private String reRateRequestId;
    private String reRateStatus;

    // Bifurcation tracking - for calls that switch from NON_MONETARY to MONETARY
    private Integer nonMonetaryUsedSeconds;
    private Integer monetaryUsedSeconds;
    private Boolean isBifurcatedCall;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime conversionTimestamp;

    // SMS tracking
    private Integer nonMonetarySmsCount;
    private Integer monetarySmsCount;

    // Refund tracking
    private Boolean isRefunded;
    private String refundReason;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime refundTimestamp;

    // Optimistic locking
    private Long version;
}
