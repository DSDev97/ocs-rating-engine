package com.telco_ocs.OCS.repository;

import com.telco_ocs.OCS.entity.PlanGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PlanGroupRepository extends JpaRepository<PlanGroup, Integer> {
    PlanGroup findByPlanGroupId(int planGroupId);
}
