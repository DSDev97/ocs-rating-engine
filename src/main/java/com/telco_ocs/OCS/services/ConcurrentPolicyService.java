package com.telco_ocs.OCS.services;

import java.util.List;

import com.telco_ocs.OCS.entity.ConcurrentPolicy;
import com.telco_ocs.OCS.helper.ConcurrentPolicyDto;

public interface ConcurrentPolicyService {

	List<ConcurrentPolicy> findAll(Integer mvnoId);

	ConcurrentPolicy findById(Long concurrentPolicyId, Integer mvnoId);

	List<ConcurrentPolicy> searchByPolicyName(String policyName, Integer mvnoId);

	ConcurrentPolicy add(ConcurrentPolicyDto concurrentPolicyDto, Integer mvnoId);

	ConcurrentPolicy update(ConcurrentPolicyDto concurrentPolicyDto, Integer mvnoId);

	void delete(Long concurrentPolicyId, Integer mvnoId);

	String changePolicyStatus(Long concurrentPolicyId, String status,Integer mvnoId);

	List<ConcurrentPolicy> getConcurrentPolicies(Integer mvnoId);

	List<ConcurrentPolicy> findByNameAndMvnoId(String policyName, Integer mvnoId);
}
