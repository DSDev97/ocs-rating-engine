package com.telco_ocs.OCS.kafka.message;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.ratingengine.enums.ServiceType;
import com.telco_ocs.OCS.ratingengine.dto.RatePackageDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RatePackageDTOMessage {
    private Long ratePackageId;
    private String packageName;
    private ServiceType serviceType;
    private PackageType packageType;        
    private String createdBy;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdDate;

    private String modifiedBy;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime modifiedDate;

    private Boolean isDeleted;
    private Boolean isPulseApplied;
    private Long pulseId;              
    private Double ratePerPulse;
    private String roundingMode;

    public RatePackageDTOMessage(RatePackageDTO dto) {
    }


    public void setPrice(Double aDouble) {
    }

}