package com.telco_ocs.OCS.ratingengine.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

@Entity
@Table(name = "tblm_rerate_request", uniqueConstraints = @UniqueConstraint(name = "rerate_request_id_uniq", columnNames = {"request_id"}))
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ReRateRequest implements Comparable<ReRateRequest> {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JoinColumn(name = "rerate_request_db_id")
    private Long id;

    @Column(name = "request_id", unique = true, nullable = false, length = 100)
    private String requestId;

    @Column(name = "audit_name", nullable = false, length = 200)
    private String auditName;

    @Column(name = "request_parameters", nullable = false, length = 1000)
    private String requestParameters;

    @Column(name = "fetch_query", columnDefinition = "TEXT")
    private String fetchQuery;

    @Column(name = "status", nullable = false, length = 50)
    private String status; // NEW, IN_PROGRESS, COMPLETED, FAILED, REJECTED

    @Column(name = "enable", nullable = false)
    private Boolean enable = true;

    @Column(name = "remark", columnDefinition = "TEXT")
    private String remark;

    @Column(name = "start_date")
    private LocalDateTime startDate;

    @Column(name = "end_date")
    private LocalDateTime endDate;

    @Column(name = "requested_at")
    private LocalDateTime requestedAt;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @Column(name = "is_delete", nullable = false)
    private Boolean isDelete = false;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "modified_at")
    private LocalDateTime modifiedAt;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "modified_by", length = 100)
    private String modifiedBy;

    @Version
    @Column(name = "version")
    private Long version;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        modifiedAt = LocalDateTime.now();
        requestedAt = LocalDateTime.now();
        if (status == null) {
            status = "NEW";
        }
        if (enable == null) {
            enable = true;
        }
        if (isActive == null) {
            isActive = true;
        }
        if (isDelete == null) {
            isDelete = false;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        modifiedAt = LocalDateTime.now();
    }

    @Override
    public int compareTo(@NotNull ReRateRequest o) {
        if(o == null) return -1;
        if (this.requestedAt == null && o.requestedAt == null) return 0;
        if (this.requestedAt == null) return -1;
        if (o.requestedAt == null) return +1;
        return this.requestedAt.compareTo(o.requestedAt);
    }
}
