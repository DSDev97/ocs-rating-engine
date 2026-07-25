package com.telco_ocs.OCS.repository;

import com.telco_ocs.OCS.entity.VLANManagement;
import com.telco_ocs.OCS.entity.VLANValidationMapping;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.querydsl.QuerydslPredicateExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface VlanValidationMappingRepository extends JpaRepository<VLANValidationMapping, Long>, QuerydslPredicateExecutor<VLANManagement> {
}
