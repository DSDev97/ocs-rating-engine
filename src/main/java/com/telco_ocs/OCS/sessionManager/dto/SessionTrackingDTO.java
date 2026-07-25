package com.telco_ocs.OCS.sessionManager.dto;

import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.enums.ServiceType;
import com.telco_ocs.OCS.enums.SessionState;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionTrackingDTO {
    
    // Session Identity
    private String sessionId;
    private String customerId;
    private String msisdn;
    private String calledNumber;
    
    // Session State
    private SessionState sessionState;
    private String status;
    private ServiceType serviceType;
    
    // Financial Tracking
    private BigDecimal reservedAmount;
    private BigDecimal consumedAmount;
    private Double totalCharge;
    private BigDecimal ratePerMinute;
    
    // Usage Tracking
    private Integer grantedUnits;
    private Integer consumedUnits;
    private Integer remainingUnits;
    private Double usagePercentage;
    
    // Reauth Tracking
    private Integer reauthCount;
    private LocalDateTime lastReauthAt;
    
    // Rating Context
    private Long ratePackageId;
    private String destinationZone;
    private String timeOfDay;
    private PackageType balanceTypeUsed;
    
    // Timestamps
    private LocalDateTime startTime;
    private LocalDateTime lastUpdateTime;
    private LocalDateTime endTime;
    private Long durationSeconds;
    
    // Event History
    private List<SessionEventDTO> events;
}
