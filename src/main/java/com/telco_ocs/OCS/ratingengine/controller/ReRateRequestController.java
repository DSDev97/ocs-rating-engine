package com.telco_ocs.OCS.ratingengine.controller;

import com.telco_ocs.OCS.Constants.UrlConstants;
import com.telco_ocs.OCS.ratingengine.dto.ReRateRequestDTO;
import com.telco_ocs.OCS.ratingengine.config.RefreshRegistry;
import com.telco_ocs.OCS.ratingengine.dto.ErrorConfigCheckStatusDTO;
import com.telco_ocs.OCS.ratingengine.model.ErrorConfigCheckResult;
import com.telco_ocs.OCS.ratingengine.registry.*;
import com.telco_ocs.OCS.ratingengine.repos.ErrorConfigCheckResultRepository;
import com.telco_ocs.OCS.ratingengine.utils.RegistryUtils;
import com.telco_ocs.OCS.ratingengine.services.ReRateRequestService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping(path= UrlConstants.BASE_API_URL+"api/v1/ocs"+"/rerate-requests")
@CrossOrigin(origins = "*")
public class ReRateRequestController {

    @Autowired
    private ReRateRequestService service;

    @Autowired
    private ErrorConfigCheckResultRepository errorConfigCheckResultRepository;

    Logger log = LoggerFactory.getLogger(ReRateRequestController.class);

    @PostMapping
    public ResponseEntity<ReRateRequestDTO> create(@RequestBody ReRateRequestDTO dto) {
        try {
            ReRateRequestDTO resp = service.createReRateRequest(dto);
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            log.error("Exception occurred on creating re-rate request: {}", e.getMessage(), e);
            throw new RuntimeException("Exception occurred on creating re-rate request: "+ e.getMessage());
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable Long id, @RequestBody ReRateRequestDTO dto) {
        try {
            ReRateRequestDTO resp = service.updateReRateRequest(dto, id);
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            log.error("Exception occurred on updating re-rate request: {}", e.getMessage(), e);
            throw new RuntimeException("Exception occurred on updating re-rate request: "+ e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        try {
            service.deleteReRateRequest(id);
            return ResponseEntity.noContent().build();
        } catch (Exception e) {
            log.error("Exception occurred on deleting re-rate request: {}", e.getMessage(), e);
            throw new RuntimeException("Exception occurred on deleting re-rate request: "+ e.getMessage());
        }
    }

    @GetMapping
    public ResponseEntity<?> fetchAll() {
        List<ReRateRequestDTO> list = service.fetchReRateRequestsWithoutPagination();
        return ResponseEntity.ok(list);
    }

    @GetMapping("/page")
    public ResponseEntity<?> fetchPage(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Page<ReRateRequestDTO> p = service.fetchReRateRequestsWithPagination(page, size);
        return ResponseEntity.ok(p);
    }

    @GetMapping("/search")
    public ResponseEntity<?> search(
            @RequestParam Map<String, String> filters,  // e.g. auditName=xyz, status=NEW, etc.
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        // you can separate "pagination" vs "non-pagination" endpoints
        Page<ReRateRequestDTO> p = service.searchWithPagination(filters, page, size);
        return ResponseEntity.ok(p);
    }

    @GetMapping("/search/all")
    public ResponseEntity<?> searchNoPage(@RequestParam Map<String, String> filters) {
        List<ReRateRequestDTO> list = service.searchWithoutPagination(filters);
        return ResponseEntity.ok(list);
    }

    @PutMapping("/editStatusAs/{status}/for/{reRateRequestId}")
    public ResponseEntity<?> editReRateStatus(@PathVariable("reRateRequestId") String reRateRequestId, @PathVariable("status") String status){
        service.editReRateStatus(reRateRequestId, status);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/refreshRatePackageGroupMappingRegistry")
    @RefreshRegistry(RatePackageGroupMappingRegistry.class)
    public ResponseEntity<?> refreshRatePackageGroupMappingRegistry(){
        log.info("Refreshing the rate package group mapping registry...");
        return ResponseEntity.ok().build();
    }

    @GetMapping("/refreshRatePackageGroupRegistry")
    @RefreshRegistry(RatePackageGroupRegistry.class)
    public ResponseEntity<?> refreshRatePackageGroupRegistry(){
        log.info("Refreshing the rate package group registry...");
        return ResponseEntity.ok().build();
    }

    @GetMapping("/refreshRatePackageRegistry")
    @RefreshRegistry(RatePackageRegistry.class)
    public ResponseEntity<?> refreshRatePackageRegistry(){
        log.info("Refreshing the rate package registry...");
        return ResponseEntity.ok().build();
    }

    @GetMapping("/refreshPulseRegistry")
    @RefreshRegistry(PulsRegistry.class)
    public ResponseEntity<?> refreshPulseRegistry(){
        log.info("Refreshing the Pulse registry...");
        return ResponseEntity.ok().build();
    }

    @GetMapping("/refreshRatedRecordDistributionRegistry")
    @RefreshRegistry(RatedRecordDistributionRegistry.class)
    public ResponseEntity<?> refreshRatedRecordDistributionRegistry(){
        log.info("Refreshing the rated record distribution registry...");
        return ResponseEntity.ok().build();
    }

    @GetMapping("/fetchErrorConfigCheckResult/{page}/{size}")
    public ResponseEntity<List<ErrorConfigCheckStatusDTO>> fetchErrorConfigCheckResult(@PathVariable("page") Integer page, @PathVariable("size") Integer size){
        log.info("Fetching error config check result page...");

        Pageable pageable = PageRequest.of(page, size);
        Page<ErrorConfigCheckResult> errorConfigCheckResultPage = errorConfigCheckResultRepository.findAll(pageable);
        List<ErrorConfigCheckStatusDTO> errorConfigCheckStatusDTOList = errorConfigCheckResultPage.getContent().parallelStream().map(RegistryUtils::toDto).collect(Collectors.toList());
        return ResponseEntity.ok(errorConfigCheckStatusDTOList);
    }
}
