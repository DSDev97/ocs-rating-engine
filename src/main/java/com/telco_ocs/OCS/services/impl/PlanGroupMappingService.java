package com.telco_ocs.OCS.services.impl;

import com.telco_ocs.OCS.entity.PlanGroup;
import com.telco_ocs.OCS.entity.PlanGroupMapping;
import com.telco_ocs.OCS.entity.PostpaidPlan;
import com.telco_ocs.OCS.kafka.message.PlanGroupMappingMsg;
import com.telco_ocs.OCS.repository.PlanGroupMappingRepository;
import com.telco_ocs.OCS.repository.PlanGroupRepository;
import com.telco_ocs.OCS.repository.PostpaidPlanRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
public class PlanGroupMappingService {

    @Autowired
    private PlanGroupMappingRepository planGroupMappingRepository;

    @Autowired
    private PostpaidPlanRepository postpaidPlanRepository;

    @Autowired
    private PlanGroupRepository planGroupRepository;

    @Transactional
    public PlanGroupMapping findById(Integer id) {
        return planGroupMappingRepository.findById(id).orElse(null);
    }

    @Transactional
    public void savePlanGroupMappingFromMsg(PlanGroupMappingMsg msg, PlanGroup planGroup) {
        log.info("Saving PlanGroupMapping - ID: {}, PlanId: {}, PlanGroupId: {}", 
                msg.getPlanGroupMappingId(), msg.getPlanId(), msg.getPlanGroupId());
        
        PlanGroupMapping mapping = planGroupMappingRepository.findById(msg.getPlanGroupMappingId()).orElse(new PlanGroupMapping());
        mapping.setPlanGroupMappingId(msg.getPlanGroupMappingId());
        mapping.setService(msg.getService());
        mapping.setValidity(msg.getValidity());
        mapping.setMvnoId(msg.getMvnoId());
        mapping.setNewofferprice(msg.getNewOfferPrice());
        
        if (msg.getPlanId() != null) {
            PostpaidPlan plan = postpaidPlanRepository.findById(msg.getPlanId()).orElse(null);
            if (plan != null) {
                mapping.setPlan(plan);
                log.info("Plan {} mapped successfully", msg.getPlanId());
            } else {
                log.error("Plan {} not found in database", msg.getPlanId());
            }
        }
        
        if (planGroup != null) {
            mapping.setPlanGroup(planGroup);
            log.info("PlanGroup {} mapped successfully", msg.getPlanGroupId());
        }
        
        planGroupMappingRepository.save(mapping);
        log.info("PlanGroupMapping saved: {}", msg.getPlanGroupMappingId());
    }
}
