package com.telco_ocs.OCS.ratingengine.controller;

import com.telco_ocs.OCS.Constants.UrlConstants;
import com.telco_ocs.OCS.ratingengine.model.RatedRecord;
import com.telco_ocs.OCS.ratingengine.services.RatedRecordService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping(path= UrlConstants.BASE_API_URL+"api/v1/ocs"+"/rated-records")
@CrossOrigin(origins = "*")
public class RatedRecordController {

    @Autowired
    private RatedRecordService ratedRecordService;

    // Get RatedRecord by ID
    @GetMapping("/{id}")
    public ResponseEntity<RatedRecord> getById(@PathVariable Long id) {
        Optional<RatedRecord> record = ratedRecordService.getRatedRecordById(id);
        return record.map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }


    // Delete by ID
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        try {
            ratedRecordService.deleteRatedRecord(id);
            return ResponseEntity.noContent().build();
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    // Get filtered column names
    @GetMapping("/columns")
    public List<String> getFilteredColumnNames() {
        return ratedRecordService.getColumnNames();
    }
}
