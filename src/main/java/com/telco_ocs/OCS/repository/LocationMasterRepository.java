package com.telco_ocs.OCS.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.querydsl.QuerydslPredicateExecutor;
import org.springframework.stereotype.Repository;

import com.telco_ocs.OCS.entity.LocationMaster;

@Repository
public interface LocationMasterRepository extends JpaRepository<LocationMaster, Long>,QuerydslPredicateExecutor<LocationMaster> {

	Optional<LocationMaster> findByLocationMasterIdAndMvnoId(Long locationMasterId, Integer mvnoId);
	
}
