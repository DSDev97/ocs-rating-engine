package com.telco_ocs.OCS.services.impl;



import com.telco_ocs.OCS.SoapApi.Dto.GenericDataDTO;
import com.telco_ocs.OCS.ratingengine.dto.RatedRecordDistributionDTO;
import com.telco_ocs.OCS.ratingengine.model.RatedRecordDistribution;
import com.telco_ocs.OCS.ratingengine.repos.RatedRecordDistribuitionRepo;
import com.telco_ocs.OCS.utils.PaginationRequestDTO;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class RatedRecordDistributionService {

    @Autowired
    private RatedRecordDistribuitionRepo repository;

    private final ModelMapper modelMapper =  new ModelMapper();

    public RatedRecordDistributionDTO save(RatedRecordDistributionDTO dto) {
        RatedRecordDistribution entity = modelMapper.map(dto, RatedRecordDistribution.class);
        RatedRecordDistribution savedEntity = repository.save(entity);

        RatedRecordDistributionDTO map = modelMapper.map(savedEntity, RatedRecordDistributionDTO.class);

        return map;
    }

    public Optional<RatedRecordDistributionDTO> getById(Long id) {
        return repository.findById(id)
                .map(entity -> modelMapper.map(entity, RatedRecordDistributionDTO.class));
    }

    public GenericDataDTO getAll(PaginationRequestDTO requestDTO) {

        GenericDataDTO response = new GenericDataDTO();
        String sortField = Optional.ofNullable(requestDTO.getSortBy())
                .filter(s -> !s.isEmpty())
                .orElse("id");
        Sort.Direction direction = (requestDTO.getSortOrder() != null && requestDTO.getSortOrder() == 0)
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;
        PageRequest pageRequest = PageRequest.of(
                requestDTO.getPage(),
                requestDTO.getPageSize(),
                Sort.by(direction, sortField)
        );

        Page<RatedRecordDistribution> all = repository.findAll(pageRequest);
        List<RatedRecordDistributionDTO> ratedRecordDistributionDTOList = all.stream()
                .filter(ex -> ex.getIsDeleted() == false)
                .map(entity -> modelMapper.map(entity, RatedRecordDistributionDTO.class))
                .collect(Collectors.toList());

        response.setDataList(ratedRecordDistributionDTOList);
        response.setResponseCode(all.hasContent() ? HttpStatus.OK.value() : HttpStatus.NO_CONTENT.value());
        response.setResponseMessage(all.hasContent() ? "Successful" : HttpStatus.NO_CONTENT.getReasonPhrase());
        response.setTotalRecords(all.getTotalElements());
        response.setPageRecords(all.getNumberOfElements());
        response.setCurrentPageNumber(all.getNumber() + 1);
        response.setTotalPages(all.getTotalPages());

        return response;
    }

    public RatedRecordDistributionDTO update(Long id, RatedRecordDistributionDTO dto) {
        Optional<RatedRecordDistribution> optionalEntity = repository.findById(id);
        if (optionalEntity.isPresent()) {
            RatedRecordDistribution entity = optionalEntity.get();
            modelMapper.map(dto, entity);  // Map the DTO to the entity
            entity.setId(id);
            RatedRecordDistribution updatedEntity = repository.save(entity);
            RatedRecordDistributionDTO map = modelMapper.map(updatedEntity, RatedRecordDistributionDTO.class);
            return map;
        }else {
            throw new RuntimeException("RatedRecordDistribution id not found");
        }
    }

    public void delete(Long id) {
        Optional<RatedRecordDistribution> byId = repository.findById(id);
        if (byId.isPresent()) {
            RatedRecordDistribution ratedRecordDistribution = byId.get();
            ratedRecordDistribution.setIsDeleted(true);
            RatedRecordDistribution save = repository.save(ratedRecordDistribution);
            RatedRecordDistributionDTO map = modelMapper.map(save, RatedRecordDistributionDTO.class);
        }
    }
}
