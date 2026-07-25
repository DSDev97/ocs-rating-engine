package com.telco_ocs.OCS.repository;

import com.telco_ocs.OCS.entity.CustQuotaResetDetails;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CustQuotaResetDetailsRepository extends JpaRepository<CustQuotaResetDetails, Integer> {
}
