package com.telco_ocs.OCS.balanceService.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import javax.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "tblm_balance", indexes = {
        @Index(name = "idx_customer_id", columnList = "customer_id"),
        @Index(name = "idx_msisdn", columnList = "msisdn")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Balance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "customer_id", nullable = false, length = 50)
    private String customerId;

    @Column(name = "plan_id", nullable = false, length = 50)
    private String planId;

    @Column(name = "msisdn", nullable = false, length = 20)
    private String msisdn;

    @Column(name = "non_monetary_available", nullable = false, precision = 15)
    private BigDecimal nonMonetaryAvailable = BigDecimal.ZERO;

    @Column(name = "non_monetary_reserved", nullable = false, precision = 15)
    private BigDecimal nonMonetaryReserved = BigDecimal.ZERO;

    @Column(name = "non_monetary_consumed", nullable = false, precision = 15)
    private BigDecimal nonMonetaryConsumed = BigDecimal.ZERO;

    @Column(name = "monetary_available", nullable = false, precision = 15)
    private BigDecimal monetaryAvailable = BigDecimal.ZERO;

    @Column(name = "monetary_reserved", nullable = false, precision = 15)
    private BigDecimal monetaryReserved = BigDecimal.ZERO;

    @Column(name = "monetary_consumed", nullable = false, precision = 15)
    private BigDecimal monetaryConsumed = BigDecimal.ZERO;

    @Column(name = "active_balance_type", nullable = false, length = 20)
    private String activeBalanceType;

    @Column(name = "sms_non_monetary_available", nullable = false, precision = 15)
    private BigDecimal smsNonMonetaryAvailable = BigDecimal.ZERO;

    @Column(name = "sms_non_monetary_consumed", nullable = false, precision = 15)
    private BigDecimal smsNonMonetaryConsumed = BigDecimal.ZERO;

    @Column(name = "sms_monetary_consumed", nullable = false, precision = 15)
    private BigDecimal smsMonetaryConsumed = BigDecimal.ZERO;

    @Column(name = "active_sms_balance_type", length = 20)
    private String activeSmsBalanceType;

    @Column(name = "currency", length = 3)
    private String currency;

    @Column(name = "quota_unit", length = 20)
    private String quotaUnit;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // Validation methods
    public boolean hasSufficientNonMonetary(BigDecimal amount) {
        return nonMonetaryAvailable.compareTo(amount) >= 0;
    }

    public boolean hasSufficientMonetary(BigDecimal amount) {
        return monetaryAvailable.compareTo(amount) >= 0;
    }

    public BigDecimal getTotalAvailable() {
        return nonMonetaryAvailable.add(monetaryAvailable);
    }

    @PrePersist
    public void onPrePersist() {
        validateBalances();
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    public void onPreUpdate() {
        validateBalances();
        this.updatedAt = LocalDateTime.now();
    }

    private void validateBalances() {
        if (nonMonetaryAvailable.compareTo(BigDecimal.ZERO) < 0 ||
                nonMonetaryReserved.compareTo(BigDecimal.ZERO) < 0 ||
                nonMonetaryConsumed.compareTo(BigDecimal.ZERO) < 0 ||
                monetaryAvailable.compareTo(BigDecimal.ZERO) < 0 ||
                monetaryReserved.compareTo(BigDecimal.ZERO) < 0 ||
                monetaryConsumed.compareTo(BigDecimal.ZERO) < 0 ||
                smsNonMonetaryAvailable.compareTo(BigDecimal.ZERO) < 0 ||
                smsNonMonetaryConsumed.compareTo(BigDecimal.ZERO) < 0 ||
                smsMonetaryConsumed.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Balance values cannot be negative - constraint violation detected");
        }
        if (activeBalanceType == null || activeBalanceType.trim().isEmpty()) {
            throw new IllegalStateException("Active balance type cannot be null or empty");
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Balance)) return false;
        Balance balance = (Balance) o;
        return Objects.equals(customerId, balance.customerId) && Objects.equals(planId, balance.planId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(customerId, planId);
    }
}
