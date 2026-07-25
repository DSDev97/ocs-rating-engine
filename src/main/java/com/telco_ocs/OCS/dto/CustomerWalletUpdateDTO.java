package com.telco_ocs.OCS.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * DTO for Customer Wallet Balance Updates - used for Kafka messaging
 * Published when wallet balance is deducted after call termination
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerWalletUpdateDTO implements Serializable {
    
    private static final long serialVersionUID = 1L;

    // Customer Identification
    private Integer customerId;
    private String username;
    private String mobile;
    private String email;
    private String firstname;
    private String lastname;
    private String custname;

    // Wallet Balance Information
    private Double previousWalletBalance;
    private Double deductedAmount;
    private Double newWalletBalance;

    // Call/Session Information
    private String sessionId;
    private Long totalCallDurationSeconds;
    private Double totalCharge;
    private String balanceTypeUsed; // MONETARY or NON_MONETARY
    private Boolean isBifurcatedCall;
    private Integer monetaryUsedSeconds;
    private Integer nonMonetaryUsedSeconds;

    // Plan Information
    private Long planId;
    private String planName;
    private String planType;

    // Update Metadata
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updateTimestamp;
    
    private String updateReason; // e.g., "CALL_TERMINATION", "VOICE_CHARGE"
    private String status; // SUCCESS, FAILED, INSUFFICIENT_BALANCE

    // Additional Context
    private Integer mvnoId;
    private String customerType; // Postpaid, Prepaid
    private String customerStatus;
}
