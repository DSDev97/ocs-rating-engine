package com.telco_ocs.OCS.balanceService.repository;

import com.telco_ocs.OCS.balanceService.model.Balance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for Balance entity.
 * Uses JPA's @Version optimistic locking mechanism instead of custom atomic operations.
 * All balance modifications should be done through entity updates with retry logic.
 */
@Repository
public interface BalanceRepository extends JpaRepository<Balance, Long> {

    @Query("SELECT b FROM Balance b WHERE b.customerId = ?1 AND b.planId = ?2")
    Optional<Balance> findByCustomerIdAndPlanId(String customerId, String planId);

    @Query("SELECT b FROM Balance b WHERE b.customerId = ?1 ORDER BY b.createdAt DESC")
    java.util.List<Balance> findAllByCustomerId(String customerId);

    @Query(value = "SELECT * FROM tblm_balance WHERE customer_id = ?1 ORDER BY created_at DESC LIMIT 1", nativeQuery = true)
    Optional<Balance> findActiveBalanceByCustomerId(String customerId);
}
