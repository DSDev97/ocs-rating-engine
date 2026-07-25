package com.telco_ocs.OCS.repository;

import com.telco_ocs.OCS.entity.CustVoiceDetails;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CustVoiceDetailsRepository extends JpaRepository<CustVoiceDetails, Integer>{
}
