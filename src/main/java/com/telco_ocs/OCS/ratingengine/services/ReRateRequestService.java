package com.telco_ocs.OCS.ratingengine.services;

import com.telco_ocs.OCS.ratingengine.dto.ReRateRequestDTO;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.Map;

public interface ReRateRequestService {

    ReRateRequestDTO createReRateRequest(ReRateRequestDTO dto);
    ReRateRequestDTO updateReRateRequest(ReRateRequestDTO dto, Long id);
    List<ReRateRequestDTO> fetchReRateRequestsWithoutPagination();
    Page<ReRateRequestDTO> fetchReRateRequestsWithPagination(Integer page, Integer size);
    void deleteReRateRequest(Long dbId);
    Page<ReRateRequestDTO> searchWithPagination(Map<String, String>  filters, Integer page, Integer size);
    List<ReRateRequestDTO> searchWithoutPagination(Map<String, String>  filters);
    void editReRateStatus(String reRateRequestId, String status);
}
