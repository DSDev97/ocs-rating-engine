package com.telco_ocs.OCS.services.impl;

import com.telco_ocs.OCS.entity.SchedularAudit;
import com.telco_ocs.OCS.repository.SchedularAuditRepository;
import com.telco_ocs.OCS.services.SchedularAuditService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class SchedularAuditServiceImpl implements SchedularAuditService {

    @Autowired
    private SchedularAuditRepository schedularAuditRepository;

    @Override
    public void saveEntity(SchedularAudit schedularAudit) {
        schedularAuditRepository.save(schedularAudit);
    }
}
