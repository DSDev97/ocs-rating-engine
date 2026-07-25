package com.telco_ocs.OCS.ratingengine.repos;

import com.telco_ocs.OCS.enums.ConstraintType;
import com.telco_ocs.OCS.ratingengine.model.VoiceRateConstraint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface RateConstraintRepository extends JpaRepository<VoiceRateConstraint, Long> {
    List<VoiceRateConstraint> findByRatePackageIdAndConstraintType(String packageId, ConstraintType constraintType);
    List<VoiceRateConstraint> findByRatePackageId(String packageId);
}
