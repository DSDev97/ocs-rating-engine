package com.telco_ocs.OCS.ratingengine.services;

import com.telco_ocs.OCS.ratingengine.dto.PulseManagementDTO;
import com.telco_ocs.OCS.ratingengine.model.PulseManagement;
import com.telco_ocs.OCS.ratingengine.repos.PulsRepository;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service("ratingEnginePulseManagementService")
public class PulseManagementService {

    @Autowired
    private PulsRepository pulsRepository;

    public void savePulse(PulseManagementDTO dto) {
        PulseManagement entity = convertDtoToEntity(dto);
        pulsRepository.save(entity);
    }

    public void updatePulse(PulseManagementDTO dto) {
        Optional<PulseManagement> existingOpt = pulsRepository.findById(dto.getId());
        existingOpt.ifPresent(existing -> {
            updateEntityFromDto(existing, dto);
            pulsRepository.save(existing);
        });
    }

    public void deletePulse(PulseManagementDTO dto) {
        Optional<PulseManagement> byId = pulsRepository.findById(dto.getId());
        if (byId.isPresent()) {
            PulseManagement pulseManagement = byId.get();
            pulseManagement.setIsDeleted(true);
            pulsRepository.save(pulseManagement);
        } else {
            throw new RuntimeException("PulseManagement not found for id: " + dto.getId());
        }
    }

    private PulseManagement convertDtoToEntity(PulseManagementDTO dto) {
        ModelMapper modelMapper = new ModelMapper();
        return modelMapper.map(dto, PulseManagement.class);
    }

    private void updateEntityFromDto(PulseManagement entity, PulseManagementDTO dto) {
        entity.setId(dto.getId());
        entity.setPulseName(dto.getPulseName());
        entity.setPulseUnit(dto.getPulseUnit());
        entity.setPulseValue(dto.getPulseValue());
//        entity.setRatePerPulse(dto.getRatePerPulse());
//        entity.setRoundingMode(dto.getRoundingMode());
        entity.setCreatedBy(entity.getCreatedBy());
        entity.setCreatedDate(entity.getCreatedDate());
        entity.setModifiedBy(entity.getModifiedBy());
        entity.setModifiedDate(entity.getModifiedDate());
    }
}
