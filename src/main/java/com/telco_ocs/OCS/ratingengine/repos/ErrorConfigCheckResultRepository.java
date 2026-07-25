package com.telco_ocs.OCS.ratingengine.repos;

import com.telco_ocs.OCS.ratingengine.model.ErrorConfigCheckResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ErrorConfigCheckResultRepository extends JpaRepository<ErrorConfigCheckResult, Long> {

    Optional<ErrorConfigCheckResult> findErrorConfigCheckResultByErrorRatedRecord_ErrorRatedRecordId(Long errorRatedRecordId);
}
