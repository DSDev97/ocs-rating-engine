package com.telco_ocs.OCS.ratingengine.mapper;

import com.telco_ocs.OCS.ratingengine.dto.RatePackageGroupMappingDTO;
import com.telco_ocs.OCS.ratingengine.model.RatePackageGroupMapping;
import org.modelmapper.ModelMapper;
import org.modelmapper.convention.MatchingStrategies;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class RatePackageGroupMappingMapper {

    @Autowired
    private ModelMapper modelMapper;

    public RatePackageGroupMapping convertDtoToEntity(RatePackageGroupMappingDTO ratePackageGroupMappingDTO) {
        modelMapper.getConfiguration().setMatchingStrategy(MatchingStrategies.LOOSE);
        RatePackageGroupMapping ratePackageGroupMapping = new RatePackageGroupMapping();
        modelMapper.map(ratePackageGroupMappingDTO , ratePackageGroupMapping);
        return ratePackageGroupMapping;
    }

    public RatePackageGroupMappingDTO convertEntityToDto(RatePackageGroupMapping ratePackageGroupMapping) {
        modelMapper.getConfiguration().setMatchingStrategy(MatchingStrategies.LOOSE);
        RatePackageGroupMappingDTO ratePackageGroupMappingDTO = new RatePackageGroupMappingDTO();
        modelMapper.map(ratePackageGroupMapping, ratePackageGroupMappingDTO);
        return ratePackageGroupMappingDTO;
    }

    public List<RatePackageGroupMapping> convertDtoToEntityList(List<RatePackageGroupMappingDTO> ratePackageGroupMappingDTOS) {
            modelMapper.getConfiguration().setMatchingStrategy(MatchingStrategies.LOOSE);
            List<RatePackageGroupMapping> ratePackageGroupMappingList = new ArrayList<>();
            ratePackageGroupMappingDTOS.forEach(ratePackageGroupMappingDTO -> {
                RatePackageGroupMapping ratePackageGroupMapping = new RatePackageGroupMapping();
                modelMapper.map(ratePackageGroupMappingDTO, ratePackageGroupMapping);
                ratePackageGroupMappingList.add(ratePackageGroupMapping);
            });
            return ratePackageGroupMappingList;
    }

    public List<RatePackageGroupMappingDTO> convertEntityToDtoList(List<RatePackageGroupMapping> ratePackageGroupMappingList) {
        modelMapper.getConfiguration().setMatchingStrategy(MatchingStrategies.LOOSE);
        List<RatePackageGroupMappingDTO> ratePackageGroupMappingDTOList = new ArrayList<>();
        ratePackageGroupMappingList.forEach(ratePackageGroupMapping -> {
            RatePackageGroupMappingDTO ratePackageGroupMappingDTO = new RatePackageGroupMappingDTO();
            modelMapper.map(ratePackageGroupMapping, ratePackageGroupMappingDTO);
            ratePackageGroupMappingDTOList.add(ratePackageGroupMappingDTO);
        });
        return ratePackageGroupMappingDTOList;
    }
}
