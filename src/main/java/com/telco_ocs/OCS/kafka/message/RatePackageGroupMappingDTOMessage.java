package com.telco_ocs.OCS.kafka.message;

import com.telco_ocs.OCS.ratingengine.dto.RatePackageGroupMappingDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RatePackageGroupMappingDTOMessage {
    private Long groupId;
    private List<RatePackageGroupMappingDTO> mappings;
}
