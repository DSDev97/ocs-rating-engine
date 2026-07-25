package com.telco_ocs.OCS.repository;

import com.telco_ocs.OCS.entity.VlanAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.querydsl.QuerydslPredicateExecutor;

public interface VlanAuditRepocitory extends JpaRepository<VlanAudit,Long>, QuerydslPredicateExecutor<VlanAudit> {
}
