package com.telco_ocs.OCS.repository;

import com.telco_ocs.OCS.entity.QOSPolicyGatewayMapping;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface QOSGatewayMappingRepository extends JpaRepository<QOSPolicyGatewayMapping, Long> {
    List<QOSPolicyGatewayMapping> findAllByQosPolicyIdOrderById(Long qosPolicyId);


}
