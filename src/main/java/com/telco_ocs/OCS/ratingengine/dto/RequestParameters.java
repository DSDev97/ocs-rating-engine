package com.telco_ocs.OCS.ratingengine.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class RequestParameters {
    private String parameterField;
    private String parameterValue;
}
