package com.telco_ocs.OCS.ratingengine.mapper;

import com.telco_ocs.OCS.ratingengine.dto.RatePackageGroupDTO;
import com.telco_ocs.OCS.ratingengine.model.RatePackageGroup;
import org.modelmapper.ModelMapper;
import org.modelmapper.convention.MatchingStrategies;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class RatePackageGroupMapper {

    @Autowired
    private ModelMapper modelMapper;

    public RatePackageGroup convertDtoToEntity(RatePackageGroupDTO ratePackageGroupDTO) {
        modelMapper.getConfiguration().setMatchingStrategy(MatchingStrategies.STRICT);
        modelMapper.typeMap(RatePackageGroupDTO.class, RatePackageGroup.class).addMappings(mapper -> {
            mapper.skip(RatePackageGroup::setModifiedDate); // Prevent ambiguity
            mapper.skip(RatePackageGroup::setCreatedDate);
        });
        RatePackageGroup ratePackageGroup = new RatePackageGroup();
        modelMapper.map(ratePackageGroupDTO , ratePackageGroup);
        return ratePackageGroup;
    }

    public RatePackageGroupDTO convertEntityToDto(RatePackageGroup ratePackageGroup) {
        modelMapper.getConfiguration().setMatchingStrategy(MatchingStrategies.STRICT);
        RatePackageGroupDTO ratePackageGroupDTO = new RatePackageGroupDTO();
        modelMapper.map(ratePackageGroup, ratePackageGroupDTO);
        return ratePackageGroupDTO;
    }

    public List<RatePackageGroup> convertDtoToEntityList(List<RatePackageGroupDTO> ratePackageGroupDTOS) {
        modelMapper.getConfiguration().setMatchingStrategy(MatchingStrategies.LOOSE);
        List<RatePackageGroup> ratePackageGroupList = new ArrayList<>();
        ratePackageGroupDTOS.forEach(ratePackageGroupDTO -> {
            RatePackageGroup ratePackageGroup = new RatePackageGroup();
            modelMapper.map(ratePackageGroupDTO, ratePackageGroup);
            ratePackageGroupList.add(ratePackageGroup);
        });
        return ratePackageGroupList;
    }

    public List<RatePackageGroupDTO> convertEntityToDtoList(List<RatePackageGroup> ratePackageGroupList) {
        modelMapper.getConfiguration().setMatchingStrategy(MatchingStrategies.LOOSE);
        List<RatePackageGroupDTO> ratePackageGroupDTOList = new ArrayList<>();
        ratePackageGroupList.forEach(ratePackageGroup -> {
            RatePackageGroupDTO ratePackageGroupDTO = new RatePackageGroupDTO();
            modelMapper.map(ratePackageGroup, ratePackageGroupDTO);
            ratePackageGroupDTOList.add(ratePackageGroupDTO);
        });
        return ratePackageGroupDTOList;
    }
}
