package com.telco_ocs.OCS.ratingengine.services.impl;

import com.telco_ocs.OCS.ratingengine.dto.ReRateRequestDTO;
import com.telco_ocs.OCS.ratingengine.model.QReRateRequest;
import com.telco_ocs.OCS.ratingengine.model.ReRateRequest;
import com.telco_ocs.OCS.ratingengine.utils.RegistryUtils;
import com.telco_ocs.OCS.ratingengine.repos.ReRateRequestRepository;
import com.telco_ocs.OCS.ratingengine.services.ReRateRequestService;
import com.querydsl.core.types.dsl.BooleanExpression;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReRateRequestServiceImpl implements ReRateRequestService {
    
    Logger log = LoggerFactory.getLogger(ReRateRequestServiceImpl.class);

    @Autowired
    private ReRateRequestRepository reRateRequestRepository;

    @Override
    public ReRateRequestDTO createReRateRequest(ReRateRequestDTO dto) {
        try {
            log.info("Creating new re-rate request for audit: {}", dto.getAuditName());

            // Validate input
            if (dto.getAuditName() == null || dto.getAuditName().trim().isEmpty()) {
                log.error("Audit name is required!");
                throw new RuntimeException("Audit name found null or empty!");
            }

            // Convert DTO to Entity
            ReRateRequest entity = new ReRateRequest();
            entity.setRequestParameters(RegistryUtils.convertParameterJsonToString(dto.getParameters()));
            entity.setRequestId(generateRequestId());
            entity.setAuditName(dto.getAuditName());
            entity.setEnable(dto.getEnable() != null ? dto.getEnable() : true);
            entity.setRemark(dto.getRemark());
            entity.setStartDate(RegistryUtils.parseDate(dto.getStartDate()));
            entity.setEndDate(RegistryUtils.parseDate(dto.getEndDate()));
            entity.setStatus("PENDING");
            entity.setIsActive(true);
            entity.setIsDelete(false);

            // Generate fetch query based on parameter field and value
            entity.setFetchQuery(buildFetchQuery());

            // Save to database and return...
            ReRateRequest savedEntity = reRateRequestRepository.save(entity);
            log.info("Successfully created re-rate request with ID: {}", savedEntity.getRequestId());
            return toDto(savedEntity);
        } catch (Exception e) {
            log.error("Error creating re-rate request", e);
            throw new RuntimeException("Failed to create re-rate request: " + e.getMessage());
        }
    }

    private String generateRequestId() {
        UUID uuid = UUID.nameUUIDFromBytes(String.valueOf(System.currentTimeMillis()).getBytes(StandardCharsets.UTF_8));
        return uuid.toString();
    }

    @Override
    public ReRateRequestDTO updateReRateRequest(ReRateRequestDTO dto, Long id) {
        try {
            log.info("Updating re-rate request with ID: {}", id);
            Optional<ReRateRequest> optionalRequest = reRateRequestRepository.findByIdActive(id);

            if (!optionalRequest.isPresent()) {
                log.error("Re-rate request not found with ID: {}", id);
                return null;
            }

            ReRateRequest entity = optionalRequest.get();
            // Only allow updates if status is COMPLETED
            if (!"COMPLETED".equalsIgnoreCase(entity.getStatus())) {
                log.error("Cannot update re-rate request with status: {}", entity.getStatus());
                return null;
            }

            // Update fields
            entity = toEntity(dto);
            ReRateRequest updatedEntity = reRateRequestRepository.save(entity);

            log.info("Successfully updated re-rate request with ID: {}", id);
            return toDto(updatedEntity);

        } catch (Exception e) {
            log.error("Error updating re-rate request with ID: {}", id, e);
            throw new RuntimeException("Exception occurred while updating re-rate request with ID: "+ id);
        }
    }

    @Override
    public List<ReRateRequestDTO> fetchReRateRequestsWithoutPagination() {
        return reRateRequestRepository.findAll().parallelStream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public Page<ReRateRequestDTO> fetchReRateRequestsWithPagination(Integer page, Integer size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<ReRateRequest> entPage = reRateRequestRepository.findAll(pageable);
        return entPage.map(this::toDto);
    }

    @Override
    public void deleteReRateRequest(Long dbId) {
        try {
            log.info("Deleting re-rate request with ID: {}", dbId);
            Optional<ReRateRequest> optionalRequest = reRateRequestRepository.findByIdActive(dbId);
            if (!optionalRequest.isPresent()) {
                log.error("Re-rate request not found with ID...");
                return;
            }

            ReRateRequest entity = optionalRequest.get();

            // Check if request is in progress
            if ("IN_PROGRESS".equals(entity.getStatus())) {
                log.error("Cannot delete re-rate request that is currently in progress...");
                return;
            }

            // Soft delete
            entity.setIsDelete(true);
            entity.setIsActive(false);
            entity.setDeletedAt(LocalDateTime.now());
            reRateRequestRepository.save(entity);
            log.info("Successfully deleted re-rate request with ID: {}", dbId);
        } catch (Exception e) {
            log.error("Error deleting re-rate request with");
        }
    }

    @Override
    public Page<ReRateRequestDTO> searchWithPagination(Map<String, String> filters, Integer page, Integer size) {
        QReRateRequest q = QReRateRequest.reRateRequest;

        BooleanExpression predicate = q.isNotNull();  // always true base

        if (filters.containsKey("auditName") && filters.get("auditName") != null && !filters.get("auditName").isEmpty()) {
            predicate = predicate.and(q.auditName.containsIgnoreCase(filters.get("auditName")));
        }
        if (filters.containsKey("status") && filters.get("status") != null && !filters.get("status").isEmpty()) {
            predicate = predicate.and(q.status.eq(filters.get("status")));
        }

        Pageable pageable = PageRequest.of(page, size);

        Page<ReRateRequest> entPage = reRateRequestRepository.findAll(predicate, pageable);
        return entPage.map(this::toDto);
    }

    @Override
    public List<ReRateRequestDTO> searchWithoutPagination(Map<String, String> filters) {
        QReRateRequest q = QReRateRequest.reRateRequest;
        List<ReRateRequest> reRateRequestList = new ArrayList<>();

        BooleanExpression predicate = q.isNotNull();

        if (filters.containsKey("auditName") && filters.get("auditName") != null && !filters.get("auditName").isEmpty()) {
            predicate = predicate.and(q.auditName.containsIgnoreCase(filters.get("auditName")));
        }
        if (filters.containsKey("status") && filters.get("status") != null && !filters.get("status").isEmpty()) {
            predicate = predicate.and(q.status.eq(filters.get("status")));
        }
        reRateRequestRepository.findAll(predicate).forEach(reRateRequestList::add);
        return reRateRequestList.parallelStream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    public void editReRateStatus(String reRateRequestId, String status) {
        try {
            Optional<ReRateRequest> reRateRequestOp = reRateRequestRepository.findByRequestId(reRateRequestId);
            if (!reRateRequestOp.isPresent()) throw new RuntimeException("Invalid Request Id Found!");

            ReRateRequest reRateRequest = reRateRequestOp.get();
            reRateRequest.setStatus(status);
            reRateRequest.setModifiedAt(LocalDateTime.now());
            reRateRequestRepository.save(reRateRequest);
        }catch(Exception ex){
            log.error("Exception occurred while updating rerate status: {} for requestId: {} | error details: {}", status, reRateRequestId, ex.getMessage());
        }
    }

    public String buildFetchQuery(){
        return "SELECT * FROM tblt_rated_record WHERE rating_status LIKE 'RATED'";
    }

    private ReRateRequestDTO toDto(ReRateRequest e) {
       return ReRateRequestDTO.builder()
               .id(e.getId())
               .requestId(e.getRequestId())
               .auditName(e.getAuditName())
               .parameters(RegistryUtils.convertParameterStringToJson(e.getRequestParameters()))
               .fetchQuery(e.getFetchQuery())
               .status(e.getStatus())
               .enable(e.getEnable())
               .remark(e.getRemark())
               .startDate(RegistryUtils.toStringDate(e.getStartDate()))
               .endDate(RegistryUtils.toStringDate(e.getEndDate()))
               .requestedAt(RegistryUtils.toStringDate(e.getRequestedAt()))
               .build();
    }

    private ReRateRequest toEntity(ReRateRequestDTO e) {
        return ReRateRequest.builder()
                .id(e.getId())
                .auditName(e.getAuditName())
                .requestParameters(RegistryUtils.convertParameterJsonToString(e.getParameters()))
                .fetchQuery(buildFetchQuery())
                .status(e.getStatus())
                .enable(e.getEnable())
                .remark(e.getRemark())
                .build();
    }
}
