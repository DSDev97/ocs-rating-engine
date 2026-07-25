package com.telco_ocs.OCS.ratingengine.services;

import com.telco_ocs.OCS.ratingengine.dto.ZoneDTO;
import com.telco_ocs.OCS.ratingengine.model.Zone;
import com.telco_ocs.OCS.ratingengine.repos.ZoneRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service("ratingEngineZoneManagementService")
@Slf4j
public class ZoneManagementService {

    @Autowired
    private ZoneRepository zoneRepository;


    @Transactional
    public void saveZone(ZoneDTO dto) {
        log.info("Saving zone: {}", dto.getZoneName());
        Zone zone = convertToEntity(dto);
        zoneRepository.save(zone);
        log.info("Zone saved successfully: {}", dto.getZoneName());
    }

    @Transactional
    public void updateZone(ZoneDTO dto) {
        log.info("Updating zone: {}", dto.getId());
        Zone zone = convertToEntity(dto);
        zoneRepository.save(zone);
        log.info("Zone updated successfully: {}", dto.getId());
    }

    @Transactional
    public void deleteZone(ZoneDTO dto) {
        log.info("Deleting zone: {}", dto.getId());
        zoneRepository.deleteById(dto.getId());
        log.info("Zone deleted successfully: {}", dto.getId());
    }

    private Zone convertToEntity(ZoneDTO dto) {
        return Zone.builder()
                .zoneId(dto.getId())
                .zoneName(dto.getZoneName())
                .prefixPattern(dto.getPrefixPattern())
                .description(dto.getDescription())
                .minLength(dto.getMinLength())
                .maxLength(dto.getMaxLength())
                .build();
    }
}
