package com.telco_ocs.OCS.ratingengine.mapper;

import com.telco_ocs.OCS.ratingengine.dto.PulseManagementDTO;
import com.telco_ocs.OCS.ratingengine.model.PulseManagement;
import org.modelmapper.ModelMapper;
import org.modelmapper.convention.MatchingStrategies;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class PulseManagementMapper {

    @Autowired
    private ModelMapper modelMapper;

    public PulseManagement convertDtoToEntity(PulseManagementDTO pulseManagementDTO) {
        modelMapper.getConfiguration().setMatchingStrategy(MatchingStrategies.STRICT);
        modelMapper.typeMap(PulseManagementDTO.class, PulseManagement.class).addMappings(mapper -> {
            mapper.skip(PulseManagement::setModifiedDate); // Prevent ambiguity
            mapper.skip(PulseManagement::setCreatedDate);
        });
        PulseManagement pulseManagement = new PulseManagement();
        modelMapper.map(pulseManagementDTO , pulseManagement);
        return pulseManagement;
    }

    public PulseManagementDTO convertEntityToDto(PulseManagement pulseManagement) {
        modelMapper.getConfiguration().setMatchingStrategy(MatchingStrategies.STRICT);
        PulseManagementDTO pulseManagementDTO = new PulseManagementDTO();
        modelMapper.map(pulseManagement, pulseManagementDTO);
        return pulseManagementDTO;
    }

    public List<PulseManagement> convertDtoToEntityList(List<PulseManagementDTO> ratePackageGroupDTOS) {
        modelMapper.getConfiguration().setMatchingStrategy(MatchingStrategies.LOOSE);
        List<PulseManagement> ratePackageGroupList = new ArrayList<>();
        ratePackageGroupDTOS.forEach(pulseManagementDTO -> {
            PulseManagement pulseManagement = new PulseManagement();
            modelMapper.map(pulseManagementDTO, pulseManagement);
            ratePackageGroupList.add(pulseManagement);
        });
        return ratePackageGroupList;
    }

    public List<PulseManagementDTO> convertEntityToDtoList(List<PulseManagement> ratePackageGroupList) {
        modelMapper.getConfiguration().setMatchingStrategy(MatchingStrategies.LOOSE);
        List<PulseManagementDTO> ratePackageGroupDTOList = new ArrayList<>();
        ratePackageGroupList.forEach(pulseManagement -> {
            PulseManagementDTO pulseManagementDTO = new PulseManagementDTO();
            modelMapper.map(pulseManagement, pulseManagementDTO);
            ratePackageGroupDTOList.add(pulseManagementDTO);
        });
        return ratePackageGroupDTOList;
    }
}
