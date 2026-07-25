package com.telco_ocs.OCS.ratingengine.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotBlank;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ReRateRequestDTO {
    private Long id;

    private String requestId;

    @NotBlank(message = "Audit name is required")
    private String auditName;

    private String fetchQuery;

    private String status;

    private Boolean enable = true;

    private String remark;

    private String startDate;

    private String endDate;

    private String requestedAt;

    private List<RequestParameters> parameters;

}
