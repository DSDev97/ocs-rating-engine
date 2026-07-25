package com.telco_ocs.OCS.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.querydsl.QuerydslPredicateExecutor;
import org.springframework.stereotype.Repository;

import com.telco_ocs.OCS.entity.AuthResponse;

@Repository
public interface AuthResponseRepository extends JpaRepository<AuthResponse, Long>,QuerydslPredicateExecutor<AuthResponse>{
	
	List<AuthResponse> findByUserName(String userName);

	List<AuthResponse> findByUserNameContaining(String userName);
}
