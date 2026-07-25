package com.telco_ocs.OCS.ratingengine.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ZoneDTO {
    private Long id;
    private String zoneName;
    private String prefixPattern;
    private String description;
    private Integer minLength;
    private Integer maxLength;
}
