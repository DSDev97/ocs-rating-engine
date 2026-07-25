package com.telco_ocs.OCS.ratingengine.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class RatePackageGroupDTO {
    private Long groupId;
    private String groupName;
    private String description;
//    private LocalDateTime expiryDate;
//    private LocalDateTime effectiveDate;
    private LocalDateTime createdDate;
    private LocalDateTime modifiedDate;
    private Boolean isDeleted;
    private List<RatePackageGroupMappingDTO> ratePackageGroupMappingDTOS;
}
