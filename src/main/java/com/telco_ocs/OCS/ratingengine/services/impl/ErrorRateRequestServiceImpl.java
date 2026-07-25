package com.telco_ocs.OCS.ratingengine.services.impl;

import com.telco_ocs.OCS.ratingengine.dto.ErrorRateRequestDTO;
import com.telco_ocs.OCS.ratingengine.model.ErrorRateRequest;
import com.telco_ocs.OCS.ratingengine.model.QErrorRateRequest;
import com.telco_ocs.OCS.ratingengine.repos.ErrorRateRequestRepository;
import com.telco_ocs.OCS.ratingengine.repos.ErrorRatedRecordRepository;
import com.telco_ocs.OCS.ratingengine.services.ErrorRateRequestService;
import com.telco_ocs.OCS.ratingengine.utils.RegistryUtils;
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
public class ErrorRateRequestServiceImpl implements ErrorRateRequestService {

    Logger log = LoggerFactory.getLogger(ErrorRateRequestServiceImpl.class);

    @Autowired
    private ErrorRateRequestRepository errorRateRequestRepository;

    @Autowired
    private ErrorRatedRecordRepository errorRatedRecordRepository;

    @Override
    public ErrorRateRequestDTO createErrorRateRequest(ErrorRateRequestDTO dto) {
        try {
            log.info("Creating new error rate request for request: {}", dto.getRequestName());

            // Validate input
            if (dto.getRequestName() == null || dto.getRequestName().trim().isEmpty()) {
                log.error("Request name is required!");
                throw new RuntimeException("Request name found null or empty!");
            }

            // Convert DTO to Entity
            ErrorRateRequest entity = new ErrorRateRequest();
            entity.setRequestParameters(RegistryUtils.convertParameterJsonToString(dto.getParameters()));
            entity.setRequestId(generateRequestId());
            entity.setRequestName(dto.getRequestName());
            entity.setEnable(dto.getEnable() != null ? dto.getEnable() : true);
            entity.setStartDate(RegistryUtils.parseDate(dto.getStartDate()));
            entity.setEndDate(RegistryUtils.parseDate(dto.getEndDate()));
            entity.setStatus("PENDING");
            entity.setIsActive(true);
            entity.setIsDelete(false);

            // Generate fetch query based on parameter field and value
            entity.setFetchQuery(buildFetchQuery());

            // Save to database and return
            ErrorRateRequest savedEntity = errorRateRequestRepository.save(entity);
            log.info("Successfully created error rate request with ID: {}", savedEntity.getRequestId());
            return toDto(savedEntity);
        } catch (Exception e) {
            log.error("Error creating error rate request", e);
            throw new RuntimeException("Failed to create error rate request: " + e.getMessage());
        }
    }

    private String generateRequestId() {
        UUID uuid = UUID.nameUUIDFromBytes(String.valueOf(System.currentTimeMillis()).getBytes(StandardCharsets.UTF_8));
        return uuid.toString();
    }

    @Override
    public ErrorRateRequestDTO updateErrorRateRequest(ErrorRateRequestDTO dto, Long id) {
        try {
            log.info("Updating error rate request with ID: {}", id);
            Optional<ErrorRateRequest> optionalRequest = errorRateRequestRepository.findByIdActive(id);

            if (!optionalRequest.isPresent()) {
                log.error("Error rate request not found with ID: {}", id);
                return null;
            }

            ErrorRateRequest entity = optionalRequest.get();
            // Only allow updates if status is COMPLETED
            if (!"COMPLETED".equalsIgnoreCase(entity.getStatus())) {
                log.error("Cannot update error rate request with status: {}", entity.getStatus());
                return null;
            }

            // Update fields
            toEntity(dto, entity);
            ErrorRateRequest updatedEntity = errorRateRequestRepository.save(entity);

            log.info("Successfully updated error rate request with ID: {}", id);
            return toDto(updatedEntity);

        } catch (Exception e) {
            log.error("Error updating error rate request with ID: {}", id, e);
            throw new RuntimeException("Exception occurred while updating error rate request with ID: " + id);
        }
    }

    @Override
    public List<ErrorRateRequestDTO> fetchErrorRateRequestsWithoutPagination() {
        return errorRateRequestRepository.findAll().parallelStream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public Page<ErrorRateRequestDTO> fetchErrorRateRequestsWithPagination(Integer page, Integer size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<ErrorRateRequest> entPage = errorRateRequestRepository.findAll(pageable);
        return entPage.map(this::toDto);
    }

    @Override
    public void deleteErrorRateRequest(Long dbId) {
        try {
            log.info("Deleting error rate request with ID: {}", dbId);
            Optional<ErrorRateRequest> optionalRequest = errorRateRequestRepository.findByIdActive(dbId);
            if (!optionalRequest.isPresent()) {
                log.error("Error rate request not found with ID...");
                return;
            }

            ErrorRateRequest entity = optionalRequest.get();

            // Check if request is in progress
            if ("IN_PROGRESS".equals(entity.getStatus())) {
                log.error("Cannot delete error rate request that is currently in progress...");
                return;
            }

            // Soft delete
            entity.setIsDelete(true);
            entity.setIsActive(false);
            entity.setDeletedAt(LocalDateTime.now());
            errorRateRequestRepository.save(entity);
            log.info("Successfully deleted error rate request with ID: {}", dbId);
        } catch (Exception e) {
            log.error("Error deleting error rate request with ID: {}", dbId, e);
        }
    }

    @Override
    public Page<ErrorRateRequestDTO> searchWithPagination(Map<String, String> filters, Integer page, Integer size) {
        QErrorRateRequest q = QErrorRateRequest.errorRateRequest;

        BooleanExpression predicate = q.isNotNull();  // always true base

        if (filters.containsKey("requestName") && filters.get("requestName") != null && !filters.get("requestName").isEmpty()) {
            predicate = predicate.and(q.requestName.containsIgnoreCase(filters.get("requestName")));
        }
        if (filters.containsKey("status") && filters.get("status") != null && !filters.get("status").isEmpty()) {
            predicate = predicate.and(q.status.eq(filters.get("status")));
        }

        Pageable pageable = PageRequest.of(page, size);

        Page<ErrorRateRequest> entPage = errorRateRequestRepository.findAll(predicate, pageable);
        return entPage.map(this::toDto);
    }

    @Override
    public List<ErrorRateRequestDTO> searchWithoutPagination(Map<String, String> filters) {
        QErrorRateRequest q = QErrorRateRequest.errorRateRequest;
        List<ErrorRateRequest> errorRateRequestList = new ArrayList<>();

        BooleanExpression predicate = q.isNotNull();

        if (filters.containsKey("requestName") && filters.get("requestName") != null && !filters.get("requestName").isEmpty()) {
            predicate = predicate.and(q.requestName.containsIgnoreCase(filters.get("requestName")));
        }
        if (filters.containsKey("status") && filters.get("status") != null && !filters.get("status").isEmpty()) {
            predicate = predicate.and(q.status.eq(filters.get("status")));
        }
        errorRateRequestRepository.findAll(predicate).forEach(errorRateRequestList::add);
        return errorRateRequestList.parallelStream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    public void editErrorRateStatus(String requestId, String status) {
        try {
            Optional<ErrorRateRequest> errorRateRequestOp = errorRateRequestRepository.findByRequestId(requestId);
            if (!errorRateRequestOp.isPresent()) throw new RuntimeException("Invalid Request Id Found!");

            ErrorRateRequest errorRateRequest = errorRateRequestOp.get();
            errorRateRequest.setStatus(status);
            errorRateRequest.setModifiedAt(LocalDateTime.now());
            errorRateRequestRepository.save(errorRateRequest);
        } catch(Exception ex) {
            log.error("Exception occurred while updating error rate status: {} for requestId: {} | error details: {}", status, requestId, ex.getMessage());
        }
    }

    public String buildFetchQuery() {
        return "SELECT * FROM tblt_error_rated_record WHERE status LIKE 'ERROR'";
    }

    private ErrorRateRequestDTO toDto(ErrorRateRequest e) {
        return ErrorRateRequestDTO.builder()
                .id(e.getId())
                .requestId(e.getRequestId())
                .requestName(e.getRequestName())
                .parameters(RegistryUtils.convertParameterStringToJson(e.getRequestParameters()))
                .fetchQuery(e.getFetchQuery())
                .status(e.getStatus())
                .enable(e.getEnable())
                .startDate(RegistryUtils.toStringDate(e.getStartDate()))
                .endDate(RegistryUtils.toStringDate(e.getEndDate()))
                .requestedAt(RegistryUtils.toStringDate(e.getRequestedAt()))
                .build();
    }

    private void toEntity(ErrorRateRequestDTO e, ErrorRateRequest entity) {
        entity.setRequestName(e.getRequestName());
        entity.setRequestParameters(RegistryUtils.convertParameterJsonToString(e.getParameters()));
        entity.setFetchQuery(buildFetchQuery());
        entity.setStatus(e.getStatus());
        entity.setEnable(e.getEnable());
        entity.setStartDate(RegistryUtils.parseDate(e.getStartDate()));
        entity.setEndDate(RegistryUtils.parseDate(e.getEndDate()));
    }
}
