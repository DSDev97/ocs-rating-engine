package com.telco_ocs.OCS.ratingengine.controller;

import com.telco_ocs.OCS.Constants.UrlConstants;
import com.telco_ocs.OCS.ratingengine.dto.ErrorRateRequestDTO;
import com.telco_ocs.OCS.ratingengine.services.ErrorRateRequestService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping(path= UrlConstants.BASE_API_URL+"api/v1/ocs" + "/error-rate-requests")
@CrossOrigin(origins = "*")
public class ErrorRateRequestController {

    @Autowired
    private ErrorRateRequestService service;

    Logger log = LoggerFactory.getLogger(ErrorRateRequestController.class);

    @PostMapping
    public ResponseEntity<ErrorRateRequestDTO> create(@RequestBody ErrorRateRequestDTO dto) {
        try {
            ErrorRateRequestDTO resp = service.createErrorRateRequest(dto);
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            log.error("Exception occurred on creating error rate request: {}", e.getMessage(), e);
            throw new RuntimeException("Exception occurred on creating error rate request: " + e.getMessage());
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable Long id, @RequestBody ErrorRateRequestDTO dto) {
        try {
            ErrorRateRequestDTO resp = service.updateErrorRateRequest(dto, id);
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            log.error("Exception occurred on updating error rate request: {}", e.getMessage(), e);
            throw new RuntimeException("Exception occurred on updating error rate request: " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        try {
            service.deleteErrorRateRequest(id);
            return ResponseEntity.noContent().build();
        } catch (Exception e) {
            log.error("Exception occurred on deleting error rate request: {}", e.getMessage(), e);
            throw new RuntimeException("Exception occurred on deleting error rate request: " + e.getMessage());
        }
    }

    @GetMapping
    public ResponseEntity<?> fetchAll() {
        List<ErrorRateRequestDTO> list = service.fetchErrorRateRequestsWithoutPagination();
        return ResponseEntity.ok(list);
    }

    @GetMapping("/page")
    public ResponseEntity<?> fetchPage(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Page<ErrorRateRequestDTO> p = service.fetchErrorRateRequestsWithPagination(page, size);
        return ResponseEntity.ok(p);
    }

    @GetMapping("/search")
    public ResponseEntity<?> search(
            @RequestParam Map<String, String> filters,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Page<ErrorRateRequestDTO> p = service.searchWithPagination(filters, page, size);
        return ResponseEntity.ok(p);
    }

    @GetMapping("/search/all")
    public ResponseEntity<?> searchNoPage(@RequestParam Map<String, String> filters) {
        List<ErrorRateRequestDTO> list = service.searchWithoutPagination(filters);
        return ResponseEntity.ok(list);
    }

    @PutMapping("/editStatusAs/{status}/for/{errorRateRequestId}")
    public ResponseEntity<?> editErrorRateStatus(@PathVariable("errorRateRequestId") String errorRateRequestId, @PathVariable("status") String status) {
        service.editErrorRateStatus(errorRateRequestId, status);
        return ResponseEntity.ok().build();
    }
}
