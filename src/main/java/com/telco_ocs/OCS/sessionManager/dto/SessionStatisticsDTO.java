package com.telco_ocs.OCS.sessionManager.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionStatisticsDTO {
    
    // CCR-Initial Statistics
    private Long totalInitialRequests;
    private Long successfulInitialRequests;
    private Long failedInitialRequests;
    
    // CCR-Update Statistics
    private Long totalUpdateRequests;
    private Long successfulUpdateRequests;
    private Long failedUpdateRequests;
    private Long reauthTriggered;
    private Long reratingTriggered;
    
    // CCR-Terminate Statistics
    private Long totalTerminateRequests;
    private Long successfulTerminateRequests;
    private Long failedTerminateRequests;
    
    // Session Statistics
    private Long activeSessions;
    private Long terminatedSessions;
    private Long totalSessions;
    
    // Financial Statistics
    private BigDecimal totalReservedAmount;
    private BigDecimal totalConsumedAmount;
    private BigDecimal totalCharges;
    
    // Usage Statistics
    private Long totalGrantedUnits;
    private Long totalConsumedUnits;
    private Double averageCallDuration;
    
    // Error Statistics
    private Long insufficientBalanceErrors;
    private Long subscriberNotFoundErrors;
    private Long planNotFoundErrors;
    private Long internalErrors;
}
