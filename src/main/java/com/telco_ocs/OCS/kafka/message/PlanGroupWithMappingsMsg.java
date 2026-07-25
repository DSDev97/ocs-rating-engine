package com.telco_ocs.OCS.kafka.message;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class PlanGroupWithMappingsMsg {
    
    private PlanGroupMsg planGroup;
    private List<PlanGroupMappingMsg> planGroupMappings;
}
