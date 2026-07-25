package com.telco_ocs.OCS.repository;

import com.telco_ocs.OCS.entity.StaffUserBusinessUnitMapping;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.querydsl.QuerydslPredicateExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StaffBusinessUnitMappingRepo extends JpaRepository<StaffUserBusinessUnitMapping,Long>, QuerydslPredicateExecutor<StaffUserBusinessUnitMapping> {
    List<StaffUserBusinessUnitMapping> findAllByStaffId(Integer staffId);
}
