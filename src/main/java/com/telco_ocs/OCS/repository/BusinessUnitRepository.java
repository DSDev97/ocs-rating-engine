package com.telco_ocs.OCS.repository;

import com.telco_ocs.OCS.entity.BusinessUnit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.querydsl.QuerydslPredicateExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface BusinessUnitRepository extends JpaRepository<BusinessUnit, Long>, QuerydslPredicateExecutor<BusinessUnit> {
}
