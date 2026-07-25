package com.telco_ocs.OCS.ratingengine.mapper;


import com.telco_ocs.OCS.config.CycleAvoidingMappingContext;
import com.telco_ocs.OCS.config.IBaseMapper;
import com.telco_ocs.OCS.ratingengine.dto.ZoneDTO;
import com.telco_ocs.OCS.ratingengine.model.Zone;
import org.modelmapper.ModelMapper;
import org.modelmapper.convention.MatchingStrategies;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Component
public class ZoneMapper implements IBaseMapper<ZoneDTO, Zone> {

    @Autowired
    private ModelMapper modelMapper;

    public Zone convertDtoToEntity(ZoneDTO zoneDTO) {
        Zone zone = new Zone();
        zone.setZoneId(zoneDTO.getId());
        zone.setZoneName(zoneDTO.getZoneName());
        zone.setPrefixPattern(zoneDTO.getPrefixPattern());
        zone.setDescription(zoneDTO.getDescription());
        zone.setMaxLength(zoneDTO.getMaxLength());
        zone.setMinLength(zoneDTO.getMinLength());
        return zone;
    }

    public ZoneDTO convertEntityToDto(Zone zone) {
        modelMapper.getConfiguration().setMatchingStrategy(MatchingStrategies.LOOSE);
        return modelMapper.map(zone, ZoneDTO.class);
    }

    public List<ZoneDTO> convertEntityToDtoList(List<Zone> zoneList) {
        List<ZoneDTO> dtoList = new ArrayList<>();
        zoneList.forEach(entity -> dtoList.add(convertEntityToDto(entity)));
        return dtoList;
    }

    @Override
    public ZoneDTO domainToDTO(Zone zone, CycleAvoidingMappingContext context) {
        return null;
    }

    @Override
    public Zone dtoToDomain(ZoneDTO dtoData, CycleAvoidingMappingContext context) {
        return null;
    }

    @Override
    public List<ZoneDTO> domainToDTO(List<Zone> zones, CycleAvoidingMappingContext context) {
        return Collections.emptyList();
    }

    @Override
    public List<Zone> dtoToDomain(List<ZoneDTO> data, CycleAvoidingMappingContext context) {
        return Collections.emptyList();
    }

    @Override
    public Zone updateDTOToDomain(ZoneDTO zoneDTO, Zone zone, CycleAvoidingMappingContext context) {
        return null;
    }
}
