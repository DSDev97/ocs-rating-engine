package com.telco_ocs.OCS.ratingengine.repos;

import com.telco_ocs.OCS.ratingengine.model.RatedRecordDistribution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RatedRecordDistribuitionRepo extends JpaRepository<RatedRecordDistribution, Long> {
    List<RatedRecordDistribution> findByIsDeletedFalse();
}
