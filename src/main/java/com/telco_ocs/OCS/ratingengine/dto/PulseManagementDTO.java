package com.telco_ocs.OCS.ratingengine.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PulseManagementDTO {
    private Long id;
    private Long ratePackageId;
    private String pulseName;
    private String pulseUnit;
    private Double pulseValue;
//    private Double ratePerPulse;
//    private String roundingMode;
    private LocalDateTime createdDate;
    private LocalDateTime modifiedDate;
    private String createdBy;
}
