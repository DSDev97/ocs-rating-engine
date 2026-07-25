package com.telco_ocs.OCS.ratingengine.utils;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RatingResult {
    private BigDecimal ratePerUnit;
    private BigDecimal baseCharge;
    private BigDecimal overageCharge;
    private BigDecimal totalCharge;
    private BigDecimal taxAmount;
    private BigDecimal finalAmount;
    private BigDecimal includedQuotaMB;
    private BigDecimal includedQuotaGB;
    private BigDecimal overageUsageMB;
    private BigDecimal overageUsageGB;
    private BigDecimal usagePercentage;
    private String overageUsageTimeInSeconds;
}
