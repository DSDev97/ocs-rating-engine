package com.telco_ocs.OCS.balanceService.service;

import com.telco_ocs.OCS.balanceService.model.Balance;
import com.telco_ocs.OCS.balanceService.repository.BalanceRepository;
import com.telco_ocs.OCS.entity.CustPlanMappping;
import com.telco_ocs.OCS.repository.CustPlanMappingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * BalanceContextResolver handles planId resolution for balance fetching.
 * 
 * In multi-plan scenario, balance must be fetched using BOTH customerId AND planId.
 * This service provides intelligent resolution strategies:
 * 
 * 1. EXPLICIT: planId provided directly (preferred)
 * 2. SESSION: planId derived from active session
 * 3. ACTIVE_PLAN: planId from customer's active plan mapping
 * 4. FALLBACK: Most recent balance for customer
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BalanceContextResolver {

    private final BalanceRepository balanceRepository;
    private final CustPlanMappingRepository custPlanMappingRepository;

    /**
     * Resolve balance with explicit planId (PRIMARY METHOD).
     * Use this whenever planId is available.
     */
    public Balance resolveBalance(String customerId, String planId) {
        log.debug("[BALANCE-RESOLVE] Explicit resolution: customer={}, plan={}", customerId, planId);
        
        return balanceRepository.findByCustomerIdAndPlanId(customerId, planId)
                .orElseThrow(() -> {
                    log.error("[BALANCE-RESOLVE] Balance not found: customer={}, plan={}", customerId, planId);
                    return new RuntimeException("Balance not found for customer: " + customerId + ", plan: " + planId);
                });
    }

    /**
     * Resolve balance with fallback to active plan.
     * Use when planId is not available but customer exists.
     * 
     * Strategy:
     * 1. Get customer's active plan from CustPlanMappping
     * 2. Fetch balance for that plan
     * 3. If not found, get most recent balance
     */
    public Balance resolveBalanceWithFallback(String customerId) {
        log.debug("[BALANCE-RESOLVE] Fallback resolution: customer={}", customerId);
        
        try {
            Integer custId = Integer.parseInt(customerId);
            List<CustPlanMappping> custPlanMapping =
                    custPlanMappingRepository.findByCustid(custId);



//            if (custPlanMapping != null) {
//                String planId = String.valueOf(custPlanMapping.getPlanId());
//                log.debug("[BALANCE-RESOLVE] Found active plan: customer={}, plan={}", customerId, planId);
//
//                Optional<Balance> balance = balanceRepository.findByCustomerIdAndPlanId(customerId, planId);
//                if (balance.isPresent()) {
//                    return balance.get();
//                }
//            }
        } catch (Exception e) {
            log.warn("[BALANCE-RESOLVE] Failed to resolve active plan: customer={}, error={}", customerId, e.getMessage());
        }
        
        // Fallback: Get most recent balance
        return balanceRepository.findActiveBalanceByCustomerId(customerId)
                .orElseThrow(() -> {
                    log.error("[BALANCE-RESOLVE] No balance found for customer: {}", customerId);
                    return new RuntimeException("Balance not found for customer: " + customerId);
                });
    }

    /**
     * Validate balance consistency.
     * Ensures balance belongs to correct customer-plan combination.
     */
    public void validateBalance(Balance balance, String customerId, String planId) {
        if (!balance.getCustomerId().equals(customerId)) {
            throw new RuntimeException("Balance customer mismatch: expected=" + customerId + 
                    ", actual=" + balance.getCustomerId());
        }
        if (!balance.getPlanId().equals(planId)) {
            throw new RuntimeException("Balance plan mismatch: expected=" + planId + 
                    ", actual=" + balance.getPlanId());
        }
        log.debug("[BALANCE-VALIDATE] Balance validated: customer={}, plan={}", customerId, planId);
    }

    /**
     * Get all balances for customer (for reporting/aggregation).
     */
    public java.util.List<Balance> getAllBalances(String customerId) {
        return balanceRepository.findAllByCustomerId(customerId);
    }
}
