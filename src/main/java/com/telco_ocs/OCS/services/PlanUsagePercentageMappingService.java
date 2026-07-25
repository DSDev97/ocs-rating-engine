package com.telco_ocs.OCS.services;

import com.telco_ocs.OCS.entity.PlanUsagePercentageMapping;

import java.util.List;

public interface PlanUsagePercentageMappingService {

    List<PlanUsagePercentageMapping> findPlanUsageMappingByPlanId(Integer planid);

    PlanUsagePercentageMapping getPlanUsageMappinglevelBylevel(Integer planid , Integer level);

}
