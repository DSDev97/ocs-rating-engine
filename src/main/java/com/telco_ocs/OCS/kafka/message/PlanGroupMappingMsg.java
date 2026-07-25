package com.telco_ocs.OCS.kafka.message;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class PlanGroupMappingMsg {

    private Integer planGroupMappingId;
    private Integer planId;
    private Integer planGroupId;
    private Double validity;
    private Integer mvnoId;
    private String service;
    private Double newOfferPrice;
    private String mvnoName;
}
