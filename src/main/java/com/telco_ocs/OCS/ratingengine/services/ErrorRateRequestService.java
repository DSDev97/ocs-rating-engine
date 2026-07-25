package com.telco_ocs.OCS.ratingengine.services;

import com.telco_ocs.OCS.ratingengine.dto.ErrorRateRequestDTO;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.Map;

public interface ErrorRateRequestService {

    ErrorRateRequestDTO createErrorRateRequest(ErrorRateRequestDTO dto);

    ErrorRateRequestDTO updateErrorRateRequest(ErrorRateRequestDTO dto, Long id);

    List<ErrorRateRequestDTO> fetchErrorRateRequestsWithoutPagination();

    Page<ErrorRateRequestDTO> fetchErrorRateRequestsWithPagination(Integer page, Integer size);

    void deleteErrorRateRequest(Long dbId);

    Page<ErrorRateRequestDTO> searchWithPagination(Map<String, String> filters, Integer page, Integer size);

    List<ErrorRateRequestDTO> searchWithoutPagination(Map<String, String> filters);

    void editErrorRateStatus(String requestId, String status);
}
