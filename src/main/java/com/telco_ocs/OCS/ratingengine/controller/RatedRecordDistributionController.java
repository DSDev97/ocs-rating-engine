package com.telco_ocs.OCS.ratingengine.controller;

import com.telco_ocs.OCS.Constants.UrlConstants;
import com.telco_ocs.OCS.SoapApi.Dto.GenericDataDTO;
import com.telco_ocs.OCS.ratingengine.dto.RatedRecordDistributionDTO;
import com.telco_ocs.OCS.services.impl.RatedRecordDistributionService;
import com.telco_ocs.OCS.utils.PaginationRequestDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.Optional;

@RestController
@RequestMapping(path= UrlConstants.BASE_API_URL+"/rated-record-distributions")
public class RatedRecordDistributionController {

    @Autowired
    private RatedRecordDistributionService ratedRecordDistributionService;

    // Create a new RatedRecordDistribution
    @PostMapping("/save")
    public GenericDataDTO create(@RequestBody RatedRecordDistributionDTO dto) {
        RatedRecordDistributionDTO createdDTO = ratedRecordDistributionService.save(dto);
        GenericDataDTO genericDataDTO = new GenericDataDTO();

        genericDataDTO.setData(createdDTO);
        genericDataDTO.setResponseCode(HttpStatus.OK.value());
        genericDataDTO.setResponseMessage("Successful");

        return genericDataDTO;
    }

    // Get a RatedRecordDistribution by ID
    @GetMapping("/{id}")
    public GenericDataDTO getById(@PathVariable Long id) {
        Optional<RatedRecordDistributionDTO> dto = ratedRecordDistributionService.getById(id);

        GenericDataDTO genericDataDTO = new GenericDataDTO();

        genericDataDTO.setData(dto.get());
        genericDataDTO.setResponseCode(HttpStatus.OK.value());
        genericDataDTO.setResponseMessage("Successful");

        return genericDataDTO;
    }

    // Get all RatedRecordDistributions
    @PostMapping("/getAll")
    public GenericDataDTO getAll(@RequestBody PaginationRequestDTO requestDTO, HttpServletRequest req) {
        return ratedRecordDistributionService.getAll(requestDTO);
    }

    // Update a RatedRecordDistribution by ID
    @PutMapping("/{id}")
    public GenericDataDTO update(
            @PathVariable Long id,
            @RequestBody RatedRecordDistributionDTO dto) {
        RatedRecordDistributionDTO updatedDTO = ratedRecordDistributionService.update(id, dto);
        GenericDataDTO genericDataDTO = new GenericDataDTO();

        genericDataDTO.setData(updatedDTO);
        genericDataDTO.setResponseCode(HttpStatus.OK.value());
        genericDataDTO.setResponseMessage("Successful");

        return genericDataDTO;
    }

    // Delete a RatedRecordDistribution by ID
    @DeleteMapping("/{id}")
    public GenericDataDTO delete(@PathVariable Long id) {
        ratedRecordDistributionService.delete(id);
        GenericDataDTO genericDataDTO = new GenericDataDTO();

        genericDataDTO.setData(null);
        genericDataDTO.setResponseCode(HttpStatus.OK.value());
        genericDataDTO.setResponseMessage("Successful");

        return genericDataDTO;
    }
}
