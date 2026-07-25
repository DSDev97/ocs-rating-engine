package com.telco_ocs.OCS.services.impl;

import com.telco_ocs.OCS.entity.PlanGroup;
import com.telco_ocs.OCS.entity.PlanGroupMapping;
import com.telco_ocs.OCS.repository.PlanGroupRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
public class PlanGroupService {

    @Autowired
    private PlanGroupRepository planGroupRepository;

    @Transactional
    public void savePlanGroup(PlanGroup planGroup) {
        log.info("Saving PlanGroup: {}", planGroup.getPlanGroupName());
        if (planGroup.getPlanMappingList() != null) {
            for (PlanGroupMapping mapping : planGroup.getPlanMappingList()) {
                mapping.setPlanGroup(planGroup);
                mapping.setMvnoId(planGroup.getMvnoId());
                mapping.setIsDelete(false);
            }
        }
        planGroupRepository.save(planGroup);
        log.info("PlanGroup saved successfully: {}", planGroup.getPlanGroupName());
    }

    @Transactional
    public void updatePlanGroup(PlanGroup planGroup) {
        log.info("Updating PlanGroup: {}", planGroup.getPlanGroupId());

        PlanGroup existing = planGroupRepository.findById(planGroup.getPlanGroupId())
                .orElseThrow(() -> new RuntimeException("PlanGroup not found"));

       
        existing.setPlanGroupName(planGroup.getPlanGroupName());
        existing.setStatus(planGroup.getStatus());
        existing.setPlantype(planGroup.getPlantype());
        existing.setPlanMode(planGroup.getPlanMode());
        existing.setMvnoId(planGroup.getMvnoId());
        existing.setBuId(planGroup.getBuId());
        existing.setPlanGroupType(planGroup.getPlanGroupType());
        existing.setCategory(planGroup.getCategory());
        existing.setAccessibility(planGroup.getAccessibility());
        existing.setAllowDiscount(planGroup.isAllowDiscount());
        existing.setOfferprice(planGroup.getOfferprice());
        existing.setInvoiceToOrg(planGroup.getInvoiceToOrg());
        existing.setRequiredApproval(planGroup.getRequiredApproval());


        if (existing.getProductPlanGroupMappingList() != null) {
            existing.getProductPlanGroupMappingList().clear();
            if (planGroup.getProductPlanGroupMappingList() != null) {
                existing.getProductPlanGroupMappingList()
                        .addAll(planGroup.getProductPlanGroupMappingList());
            }
        }

     
        if (existing.getPlanMappingList() != null) {
            existing.getPlanMappingList().clear();
            if (planGroup.getPlanMappingList() != null) {
                existing.getPlanMappingList()
                        .addAll(planGroup.getPlanMappingList());
            }
        }
        if (existing.getPlanMappingList() != null) {

            for (PlanGroupMapping oldMapping : existing.getPlanMappingList()) {
                oldMapping.setIsDelete(true);
            }

            existing.getPlanMappingList().clear();


            if (planGroup.getPlanMappingList() != null) {

                for (PlanGroupMapping newMapping : planGroup.getPlanMappingList()) {


                    newMapping.setPlanGroup(existing);          // FK binding
                    newMapping.setMvnoId(existing.getMvnoId()); // MVNO consistency
                    newMapping.setIsDelete(false);              // Active record

                    if (newMapping.getService() == null) {
                        log.warn("Skipping mapping due to null service");
                        continue;
                    }

                    existing.getPlanMappingList().add(newMapping);
                }
            }
        }

        

        planGroupRepository.save(existing);
    }
    @Transactional
    public void softDeletePlanGroup(Integer planGroupId) {
        log.info("Soft deleting PlanGroup with id: {}", planGroupId);

        PlanGroup existing = planGroupRepository.findById(planGroupId)
                .orElseThrow(() -> new RuntimeException(
                        "PlanGroup not found with id: " + planGroupId));

        existing.setIsDelete(true);

        if (existing.getPlanMappingList() != null) {
            for (PlanGroupMapping mapping : existing.getPlanMappingList()) {
                mapping.setIsDelete(true);
            }
        }

        planGroupRepository.save(existing);
        log.info("PlanGroup soft-deleted successfully with id: {}", planGroupId);
    }
}
