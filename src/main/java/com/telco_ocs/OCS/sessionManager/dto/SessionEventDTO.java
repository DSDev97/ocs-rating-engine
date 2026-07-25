package com.telco_ocs.OCS.sessionManager.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionEventDTO {
    
    private String eventType; // INITIAL, UPDATE, REAUTH, RERATING, TERMINATE
    private LocalDateTime timestamp;
    private Integer grantedUnits;
    private Integer consumedUnits;
    private BigDecimal reservedAmount;
    private BigDecimal consumedAmount;
    private String ratePerMinute;
    private String timeOfDay;
    private String details;
}
