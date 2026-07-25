package com.telco_ocs.OCS.ratingengine.dto;

import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.enums.ServiceType;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Data
@Getter
@Setter
public class RatePackageDTO {

    private Long id;

    private String packageName;

    private ServiceType serviceType;

//    private String rate;

//    private String rateUnit; // e.g., GB

    private String roundingMode; // UPPER or DEFAULT

//    private LocalDateTime  effectiveDate;
//
//    private LocalDateTime  expiryDate;

    // Audit Fields
    private String createdBy;

    private LocalDateTime  createdDate;

    private String modifiedBy;

    private LocalDateTime  modifiedDate;

    private Long pulseManagement;
    private Boolean isPulseApplied = true;
    private Long pulseId;
    private String pulseName;
    private Double ratePerPulse;
    private PackageType packageType;
}
