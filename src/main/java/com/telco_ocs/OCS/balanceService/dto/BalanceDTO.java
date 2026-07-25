package com.telco_ocs.OCS.balanceService.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BalanceDTO {
    private String customerId;
    private String msisdn;
    private BigDecimal availableBalance;
    private BigDecimal reservedBalance;
    private BigDecimal totalConsumed;
    private String balanceType;
    private String currency;
    private String quotaUnit;
    private Long version; // Added for debugging optimistic locking
}
