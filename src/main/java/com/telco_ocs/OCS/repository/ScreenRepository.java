package com.telco_ocs.OCS.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.telco_ocs.OCS.entity.Screens;

@Repository
public interface ScreenRepository extends JpaRepository<Screens, Long> {
	
}
