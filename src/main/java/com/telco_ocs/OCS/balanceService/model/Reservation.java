package com.telco_ocs.OCS.balanceService.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import javax.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "tblm_reservation", indexes = {
        @Index(name = "idx_reservation_session", columnList = "session_id"),
        @Index(name = "idx_reservation_subscriber", columnList = "customer_id"),
        @Index(name = "idx_reservation_status", columnList = "status")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "reservation_id")
    private Long id;

    @Column(name = "session_id", nullable = false, length = 100)
    private String sessionId;

    @Column(name = "customer_id", nullable = false, length = 50)
    private String customerId;

    @Column(name = "reserved_amount", precision = 15, scale = 4)
    private BigDecimal reservedAmount = BigDecimal.ZERO; // For MONETARY only

    @Column(name = "consumed_amount", precision = 15, scale = 4)
    private BigDecimal consumedAmount = BigDecimal.ZERO; // For MONETARY only

    @Column(name = "granted_units", nullable = false)
    private Integer grantedUnits; // in seconds for voice (tracks units for both MONETARY and NON_MONETARY)

    @Column(name = "consumed_units", nullable = false)
    private Integer consumedUnits = 0;

    @Column(name = "refund_amount", precision = 15, scale = 4)
    private BigDecimal refundAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ReservationStatus status = ReservationStatus.ACTIVE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "settled_at")
    private LocalDateTime settledAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public enum ReservationStatus {
        ACTIVE,
        SETTLED,
        RELEASED,
        EXPIRED
    }
}
