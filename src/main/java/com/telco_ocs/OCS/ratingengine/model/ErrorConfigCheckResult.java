package com.telco_ocs.OCS.ratingengine.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import javax.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "tblm_error_config_check_result")
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ErrorConfigCheckResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JoinColumn(name = "id")
    private Long id;

    @OneToOne(fetch = FetchType.EAGER, cascade = CascadeType.ALL)
    @JoinColumn(name = "error_rated_record_id")
    private ErrorRatedRecord errorRatedRecord;

    @Column(name = "error_message")
    private String errorMessage;

    @Column(name = "ready")
    private Boolean ready = false;

    @Column(name = "successful_checks")
    private String successfulChecks;

    @Column(name = "failures")
    private String failures;

    @Column(name = "create_date_time")
    private LocalDateTime createDateTime = LocalDateTime.now();

    @Column(name = "update_date_time")
    private LocalDateTime updateDateTime = LocalDateTime.now();

    @Column(name = "error_rate_request_id")
    private String errorRateReqId;

    @PreUpdate
    private void onUpdate(){
        this.updateDateTime = LocalDateTime.now();
    }
}
