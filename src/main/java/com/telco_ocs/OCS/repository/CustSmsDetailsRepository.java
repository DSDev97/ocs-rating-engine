package com.telco_ocs.OCS.repository;


import com.telco_ocs.OCS.entity.CustSmsDetails;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CustSmsDetailsRepository extends JpaRepository<CustSmsDetails, Integer>{

}
