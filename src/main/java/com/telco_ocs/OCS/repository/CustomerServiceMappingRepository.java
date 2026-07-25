package com.telco_ocs.OCS.repository;

import com.telco_ocs.OCS.entity.CustomerServiceMapping;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerServiceMappingRepository extends JpaRepository<CustomerServiceMapping, Integer> {
    List<CustomerServiceMapping> findByCustIdAndIsDeleted(Integer custId, Boolean isDeleted);

    List<CustomerServiceMapping> findByCustId(Integer custId);

    Optional<CustomerServiceMapping> findByCustIdAndServiceId(Integer custId, Long serviceId);

    Optional<CustomerServiceMapping> findFirstByImsiAndIsDeleted(String imsi, Boolean isDeleted);
}
