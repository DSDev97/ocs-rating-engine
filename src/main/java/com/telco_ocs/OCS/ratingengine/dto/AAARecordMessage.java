package com.telco_ocs.OCS.ratingengine.dto;

import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Getter
@Setter
public class AAARecordMessage {

    private String messageId;
    private String sessionId;
    private Integer customerId;
    private String username;
    private String nasIp;
    private String nasPort;
    private String framedIpAddress;
    private String macAddress;
    private String calledStationId;
    private String callingStationId;
    private String acctSessionId;
    private String acctMultiSessionId;
    private String acctLinkCount;
    
    // Data usage information
    private BigDecimal inputOctets;
    private BigDecimal outputOctets;
    private BigDecimal totalDataUsageBytes;
    private BigDecimal totalDataUsageMB;
    private BigDecimal totalDataUsageGB;
    
    // Session timing
    private LocalDateTime sessionStartTime;
    private LocalDateTime sessionEndTime;
    private Long sessionDurationSeconds;
    private String acctStatusType; // Start, Stop, Interim-Update, Accounting-On, Accounting-Off
    
    // Service information
    private String serviceType;
    private String framedProtocol;
    private String userServiceType;
    private String acctAuthentic;
    private String acctTerminateCause;
    
    // Additional fields
    private String realm;
    private String nasIdentifier;
    private String nasPortType;
    private String connectInfo;
    private String acctDelayTime;
    private String acctInputOctets;
    private String acctOutputOctets;
    private String acctSessionTime;
    private String acctInputPackets;
    private String acctOutputPackets;
    private String acctLinkCountValue;
    private String acctMultiSessionIdValue;
    private String acctInputGigawords;
    private String acctOutputGigawords;
    
    // Raw AAA data
    private String rawAaaData;
    private LocalDateTime messageTimestamp;
    private String sourceSystem = "AAA";
    private String messageVersion = "1.0";
    private Long cprId;

    // Helper methods for validation
    public boolean isValid() {
        return customerId != null && 
               username != null && 
               !username.trim().isEmpty() &&
               sessionId != null && 
               !sessionId.trim().isEmpty() &&
               nasIp != null && 
               !nasIp.trim().isEmpty() &&
               sessionStartTime != null &&
               sessionEndTime != null &&
               sessionEndTime.isAfter(sessionStartTime) &&
               totalDataUsageBytes != null &&
               cprId != null &&
               totalDataUsageBytes.compareTo(BigDecimal.ZERO) >= 0;
    }

    public String getValidationErrorMessage() {
        if (customerId == null) return "Customer ID is required";
        if (username == null || username.trim().isEmpty()) return "Username is required";
        if (sessionId == null || sessionId.trim().isEmpty()) return "Session ID is required";
        if (nasIp == null || nasIp.trim().isEmpty()) return "NAS IP is required";
        if (sessionStartTime == null) return "Session start time is required";
        if (sessionEndTime == null) return "Session end time is required";
        if (!sessionEndTime.isAfter(sessionStartTime)) return "Session end time must be after start time";
        if (totalDataUsageBytes == null) return "Total data usage bytes is required";
        if (totalDataUsageBytes.compareTo(BigDecimal.ZERO) < 0) return "Total data usage bytes cannot be negative";
        return null;
    }

    // Helper method to calculate data usage if not provided
    public void calculateDataUsage() {
        if (totalDataUsageBytes == null) {
            BigDecimal input = acctInputOctets != null ? BigDecimal.valueOf(Long.valueOf(acctInputOctets)) : BigDecimal.ZERO;
            BigDecimal output = acctOutputOctets != null ? BigDecimal.valueOf(Long.valueOf(acctOutputOctets)) : BigDecimal.ZERO;

            totalDataUsageBytes = input.add(output);
            totalDataUsageMB = totalDataUsageBytes.divide(new BigDecimal("1048576"), 4, java.math.RoundingMode.HALF_UP);
            totalDataUsageGB = totalDataUsageBytes.divide(new BigDecimal("1073741824"), 6, java.math.RoundingMode.HALF_UP);
        }
    }

    // Helper method to calculate session duration if not provided
    public void calculateSessionDuration() {
        if (sessionDurationSeconds == null && sessionStartTime != null && sessionEndTime != null) {
            sessionDurationSeconds = java.time.Duration.between(sessionStartTime, sessionEndTime).getSeconds();
        }
    }
} 
