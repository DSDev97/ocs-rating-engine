package com.telco_ocs.OCS.repository;

import com.telco_ocs.OCS.entity.TimeBasePolicyDetails;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TimeBasePolicyDetailsRepository extends JpaRepository<TimeBasePolicyDetails , Long> {
}
