package com.telco_ocs.OCS.ratingengine.services;

import com.telco_ocs.OCS.ratingengine.dto.RatedRecordDistributionDTO;
import com.telco_ocs.OCS.ratingengine.model.RatedRecordDistribution;
import com.telco_ocs.OCS.ratingengine.repos.RatedRecordDistribuitionRepo;

import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service("ratingEngineRatedRecordDistributionService")
public class RatedRecordDistributionService {

    @Autowired
    private RatedRecordDistribuitionRepo repository;

    private final ModelMapper modelMapper =  new ModelMapper();

    public RatedRecordDistributionDTO save(RatedRecordDistributionDTO dto) {
        RatedRecordDistribution entity = modelMapper.map(dto, RatedRecordDistribution.class);
        RatedRecordDistribution savedEntity = repository.save(entity);
        return modelMapper.map(savedEntity, RatedRecordDistributionDTO.class);
    }

    public Optional<RatedRecordDistributionDTO> getById(Long id) {
        return repository.findById(id)
                .map(entity -> modelMapper.map(entity, RatedRecordDistributionDTO.class));
    }

//    public List<RatedRecordDistributionDTO> getAll() {
//        return repository.findAll().stream()
//                .map(entity -> modelMapper.map(entity, RatedRecordDistributionDTO.class))
//                .collect(Collectors.toList());
//    }

    public RatedRecordDistributionDTO update(Long id, RatedRecordDistributionDTO dto) {
        Optional<RatedRecordDistribution> optionalEntity = repository.findById(id);
        if (optionalEntity.isPresent()) {
            RatedRecordDistribution entity = optionalEntity.get();
            modelMapper.map(dto, entity);  // Map the DTO to the entity
            RatedRecordDistribution updatedEntity = repository.save(entity);
            return modelMapper.map(updatedEntity, RatedRecordDistributionDTO.class);
        }
        return null;  // or throw some exception if needed
    }

    public void delete(Long id) {
        Optional<RatedRecordDistribution> byId = repository.findById(id);
        if(byId.isPresent()){
            byId.get().setIsDeleted(true);
            repository.save(byId.get());
        }
    }
}
