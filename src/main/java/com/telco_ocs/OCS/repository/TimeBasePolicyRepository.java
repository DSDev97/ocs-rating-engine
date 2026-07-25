package com.telco_ocs.OCS.repository;

import com.telco_ocs.OCS.entity.TimeBasePolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TimeBasePolicyRepository  extends JpaRepository<TimeBasePolicy , Long> {
}
