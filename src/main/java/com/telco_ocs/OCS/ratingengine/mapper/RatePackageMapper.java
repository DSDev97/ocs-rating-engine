package com.telco_ocs.OCS.ratingengine.mapper;

import com.telco_ocs.OCS.config.CycleAvoidingMappingContext;
import com.telco_ocs.OCS.config.IBaseMapper;
import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.ratingengine.dto.RatePackageDTO;
import com.telco_ocs.OCS.ratingengine.enums.ServiceType;
import com.telco_ocs.OCS.ratingengine.model.PulseManagement;
import com.telco_ocs.OCS.ratingengine.model.RatePackage;
import org.modelmapper.ModelMapper;
import org.modelmapper.convention.MatchingStrategies;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Component
public class RatePackageMapper implements IBaseMapper<RatePackageDTO, RatePackage> {

    @Autowired
    private ModelMapper modelMapper;

    public RatePackage convertDtoToEntity(RatePackageDTO ratePackageDTO) {
        RatePackage ratePackage = new RatePackage();
        ratePackage.setId(ratePackageDTO.getId());
        ratePackage.setPackageName(ratePackageDTO.getPackageName());
        ratePackage.setServiceType(ServiceType.valueOf(String.valueOf(ratePackageDTO.getServiceType())));
        ratePackage.setCreatedDate(ratePackageDTO.getCreatedDate());
        ratePackage.setModifiedDate(ratePackageDTO.getModifiedDate());
        ratePackage.setCreatedBy(ratePackageDTO.getCreatedBy());
        ratePackage.setModifiedBy(ratePackageDTO.getCreatedBy());
        ratePackage.setIsPulseApplied(ratePackageDTO.getIsPulseApplied());
        ratePackage.setPackageType(PackageType.valueOf(String.valueOf(ratePackageDTO.getPackageType())));

        PulseManagement pulseManagement = new PulseManagement();
        pulseManagement.setId(ratePackageDTO.getPulseId());
        pulseManagement.setPulseName(ratePackageDTO.getPulseName());


        ratePackage.setRoundingMode(ratePackageDTO.getRoundingMode());
        ratePackage.setRatePerPulse(ratePackageDTO.getRatePerPulse());

        ratePackage.setPulse(pulseManagement);
        return ratePackage;
    }

    public RatePackageDTO convertEntityToDto(RatePackage ratePackage) {
        modelMapper.getConfiguration().setMatchingStrategy(MatchingStrategies.LOOSE);
        modelMapper.getConfiguration().setAmbiguityIgnored(true);
        RatePackageDTO dto = modelMapper.map(ratePackage, RatePackageDTO.class);
        dto.setPulseManagement(ratePackage.getPulse().getId());
        return dto;
    }

//    public List<RatePackage> toEntityList(List<RatePackageDTO> ratePackageDTOS) {
//        List<RatePackage> ratePackageList = new ArrayList<>();
//        ratePackageDTOS.forEach(dto -> ratePackageList.add(convertDtoToEntity(dto)));
//        return ratePackageList;
//    }

    public List<RatePackageDTO> convertEntityToDtoList(List<RatePackage> ratePackageList) {
        List<RatePackageDTO> dtoList = new ArrayList<>();
        ratePackageList.forEach(entity -> dtoList.add(convertEntityToDto(entity)));
        return dtoList;
    }

    @Override
    public RatePackageDTO domainToDTO(RatePackage ratePackage, CycleAvoidingMappingContext context) {
        return null;
    }

    @Override
    public RatePackage dtoToDomain(RatePackageDTO dtoData, CycleAvoidingMappingContext context) {
        return null;
    }

    @Override
    public List<RatePackageDTO> domainToDTO(List<RatePackage> ratePackages, CycleAvoidingMappingContext context) {
        return Collections.emptyList();
    }

    @Override
    public List<RatePackage> dtoToDomain(List<RatePackageDTO> data, CycleAvoidingMappingContext context) {
        return Collections.emptyList();
    }

    @Override
    public RatePackage updateDTOToDomain(RatePackageDTO ratePackageDTO, RatePackage ratePackage, CycleAvoidingMappingContext context) {
        return null;
    }
}
