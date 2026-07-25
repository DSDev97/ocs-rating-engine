package com.telco_ocs.OCS.sessionManager.model;

import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.enums.ServiceType;
import com.telco_ocs.OCS.enums.SessionState;
import com.telco_ocs.OCS.ratingengine.model.RatingContext;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.vladmihalcea.hibernate.type.json.JsonStringType;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import org.hibernate.annotations.Type;
import org.hibernate.annotations.TypeDef;

import javax.persistence.*;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "active_sessions", indexes = {
        @Index(name = "idx_session_id", columnList = "session_id", unique = true),
        @Index(name = "idx_subscriber_session", columnList = "customer_id"),
        @Index(name = "idx_session_status", columnList = "status")
})
@TypeDef(name = "json", typeClass = JsonStringType.class) // ← Add this
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class CallSession implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, unique = true, length = 100)
    private String sessionId;

    @Column(name = "customer_id", nullable = false, length = 50)
    private String customerId;

    @Column(name = "msisdn", nullable = false, length = 20)
    private String msisdn;

    @Column(name = "called_number", nullable = false, length = 20)
    private String calledNumber;

    // Customer high-level data
    @Column(name = "customer_name", length = 100)
    private String customerName;

    @Column(name = "plan_id", length = 50)
    private String planId;

    @Column(name = "plan_name", length = 100)
    private String planName;

    @Column(name = "group_id", length = 50)
    private String groupId;

    @Column(name = "service_type", nullable = false)
    @Enumerated(EnumType.STRING)
    private ServiceType serviceType = ServiceType.VOICE;

    @Column(name = "service_state", nullable = false)
    @Enumerated(EnumType.STRING)
    private SessionState sessionState = SessionState.ACTIVE;

    // Session financial data
    @Column(name = "granted_units", nullable = false)
    private Integer grantedUnits = 0; // Total granted (seconds) - tracks units for both MONETARY and NON_MONETARY

    @Column(name = "consumed_units", nullable = false)
    private Integer consumedUnits = 0; // Overall used units across all events

    @Column(name = "remaining_units", nullable = false)
    private Integer remainingUnits = 0; // Available units before reauth

    @Column(name = "reserved_amount", nullable = false, precision = 15, scale = 4)
    private BigDecimal reservedAmount = BigDecimal.ZERO; // Reserved currency (MONETARY only)

    @Column(name = "consumed_amount", nullable = false, precision = 15, scale = 4)
    private BigDecimal consumedAmount = BigDecimal.ZERO;

    @Column(name = "rate_per_minute", precision = 10, scale = 4)
    private BigDecimal ratePerMinute;

    @Column(name = "destination_zone", length = 50)
    private String zone;

    @Column(name = "rate_package_id")
    private Long ratePackageId;

    @Column(name = "package_group_id")
    private Long packageGroupId;

    @Enumerated(EnumType.STRING)
    @Column(name = "balance_type_used", nullable = false, length = 20)
    private PackageType balanceTypeUsed;

    // Session state
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SessionStatus status = SessionStatus.ACTIVE;

    // Reauthorization tracking
    @Column(name = "reauth_count", nullable = false)
    private Integer reauthCount = 0;

    @Column(name = "last_reauth_at")
    private LocalDateTime lastReauthAt;

    // Timestamps
    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "last_update_time")
    private LocalDateTime lastUpdateTime;

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @Column(name = "total_charge")
    private Double totalCharge;

    @Column(name = "pulse_count")
    private Integer pulseCount;

    @Column(name="reserved_units")
    private BigDecimal reservedUnits = BigDecimal.ZERO;

    // Bifurcation tracking - for calls that switch from NON_MONETARY to MONETARY
    @Column(name = "non_monetary_consumed_units")
    private Integer nonMonetaryConsumedUnits = 0;

    // Add to CallSession.java
    @Column(name = "pulse_value")
    private Integer nonMonetaryPulseValue = 0;

    @Column(name = "pulse_unit")
    private String nonMonetaryPulseUnit = "SECOND";

    @Column(name = "rounding_mode")
    private String nonMonetaryRoundingMode = "LOWER";

    @Column(name = "monetary_consumed_units")
    private Integer monetaryConsumedUnits = 0;

    @Column(name = "conversion_timestamp")
    private LocalDateTime conversionTimestamp;

    @Column(name = "is_bifurcated_call")
    private Boolean isBifurcatedCall = false;

    // Rating context (cached for smart caching)
    @Type(type = "json") // Requires hibernate-types dependency
    @Column(name = "rating_context", columnDefinition = "json")
    private RatingContext ratingContext;

    @PrePersist
    protected void onCreate() {
        if (startTime == null) {
            startTime = LocalDateTime.now();
        }
        lastUpdateTime = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        lastUpdateTime = LocalDateTime.now();
    }

    // Calculate remaining percentage
    @Transient
    public double getRemainingPercentage() {
        if (grantedUnits == 0) return 0;
        return ((double) remainingUnits / grantedUnits) * 100;
    }

    // Check if re-authorization needed
    @Transient
    public boolean needsReauthorization() {
        return getRemainingPercentage() < 20.0;
    }

    public enum SessionStatus {
        ACTIVE,
        TERMINATED,
        SUSPENDED,
        FAILED
    }
}
