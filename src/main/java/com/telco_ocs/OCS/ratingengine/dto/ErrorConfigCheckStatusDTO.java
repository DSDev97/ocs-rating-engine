package com.telco_ocs.OCS.ratingengine.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ErrorConfigCheckStatusDTO {

    private Long id;
    private Boolean isConfigReady;
    private List<String> failureData;
    private List<String> successData;
    private String errorMessage;
    private Long errorRatedRecordId;
    private String errorRateReqId;
}
