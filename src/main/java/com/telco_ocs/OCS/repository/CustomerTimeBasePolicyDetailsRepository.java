package com.telco_ocs.OCS.repository;

import com.telco_ocs.OCS.entity.CustomerTimeBasePolicyDetails;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CustomerTimeBasePolicyDetailsRepository extends JpaRepository<CustomerTimeBasePolicyDetails, Long> {

}
