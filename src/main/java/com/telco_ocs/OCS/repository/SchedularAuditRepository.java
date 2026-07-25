package com.telco_ocs.OCS.repository;

import com.telco_ocs.OCS.entity.SchedularAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SchedularAuditRepository extends JpaRepository<SchedularAudit, Long> {

}
