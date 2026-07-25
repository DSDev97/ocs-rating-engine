package com.telco_ocs.OCS.ratingengine.services;

import com.telco_ocs.OCS.ratingengine.model.RatedRecord;
import com.telco_ocs.OCS.ratingengine.repos.RatedRecordRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;

import java.lang.reflect.Field;
import java.util.List;
import javax.persistence.Column;

@Service("ratingEngineRatedRecordService")
public class RatedRecordService {

    @Autowired
    private RatedRecordRepository ratedRecordRepository;

    public static final List<String> commonColumnNames = new ArrayList<>();

    static {
        commonColumnNames.add("rated_by");
        commonColumnNames.add("created_date");
        commonColumnNames.add("modified_date");
        commonColumnNames.add("overage_usage_time_seconds");

        commonColumnNames.add("rating_error_message");
        commonColumnNames.add("usage_percentage");
        commonColumnNames.add("overage_usage_gb");
        commonColumnNames.add("overage_usage_mb");

        commonColumnNames.add("included_quota_gb");
        commonColumnNames.add("included_quota_mb");
        commonColumnNames.add("final_amount");
        commonColumnNames.add("tax_amount");

        commonColumnNames.add("base_charge");
        commonColumnNames.add("overage_charge");
        commonColumnNames.add("total_charge");
        commonColumnNames.add("rate_per_unit");

        commonColumnNames.add("rate_package_group_id");
        commonColumnNames.add("rate_package_id");
        commonColumnNames.add("postpaid_plan_id");
        commonColumnNames.add("session_duration_seconds");

        commonColumnNames.add("total_data_usage_mb");
        commonColumnNames.add("total_data_usage_gb");
        commonColumnNames.add("session_start_time");
        commonColumnNames.add("session_end_time");
        commonColumnNames.add("total_data_usage_bytes");
    }

    public Optional<RatedRecord> getRatedRecordById(Long id) {
        return ratedRecordRepository.findById(id);
    }


//    public List<RatedRecord> getAllRatedRecords() {
//        return ratedRecordRepository.findAll();
//    }

    public void deleteRatedRecord(Long id) {
        if (!ratedRecordRepository.existsById(id)) {
            throw new RuntimeException("RatedRecord not found with id: " + id);
        }
        ratedRecordRepository.deleteById(id);
    }


    public List<String> getColumnNames() {
        List<String> columnNames = new ArrayList<>();

        for (Field field : RatedRecord.class.getDeclaredFields()) {
            Column column = field.getAnnotation(Column.class);
            if (column != null && !column.name().isEmpty()) {
                columnNames.add(column.name());
            }
        }

        columnNames.removeAll(commonColumnNames);

        return columnNames;
    }
}
