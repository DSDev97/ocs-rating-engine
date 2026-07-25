package com.telco_ocs.OCS.balanceService.service;

import com.telco_ocs.OCS.dto.CustomerWalletUpdateDTO;
import com.telco_ocs.OCS.entity.Customers;
import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.kafka.CustomerWalletKafkaProducer;
import com.telco_ocs.OCS.repository.CustomersRepository;
import com.telco_ocs.OCS.sessionManager.model.CallSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Service to handle Customer Wallet Balance deduction and Kafka publishing
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CustomerWalletService {

    private final CustomersRepository customersRepository;
    private final CustomerWalletKafkaProducer customerWalletKafkaProducer;

    /**
     * Deduct wallet balance for a customer after call termination
     * Only deducts if balance type is MONETARY
     * 
     * @param customerId the customer ID
     * @param totalCharge the total charge to deduct
     * @param session the call session
     * @return CustomerWalletUpdateDTO with update details
     */
    @Transactional
    public CustomerWalletUpdateDTO deductWalletBalance(String customerId, BigDecimal totalCharge, CallSession session) {
        try {
            Integer custId = Integer.parseInt(customerId);
            Customers customer = customersRepository.findByCustomerId(custId);
            
            if (customer == null) {
                log.error("[WALLET-DEDUCT] Customer not found: {}", customerId);
                return buildErrorResponse(customerId, totalCharge, session, "CUSTOMER_NOT_FOUND");
            }

            // Only deduct for MONETARY balance type
            if (session.getBalanceTypeUsed() != PackageType.MONETARY) {
                log.info("[WALLET-DEDUCT] Skipping wallet deduction for NON_MONETARY call: customer={}, session={}", 
                        customerId, session.getSessionId());
                return buildSkippedResponse(customer, totalCharge, session);
            }

            Double currentWalletBalance = customer.getWalletbalance();
            if (currentWalletBalance == null) {
                currentWalletBalance = 0.0;
            }

            Double chargeAmount = totalCharge.doubleValue();
            Double previousBalance = currentWalletBalance;
            Double newBalance;

            // Check if sufficient balance
            if (currentWalletBalance < chargeAmount) {
                log.warn("[WALLET-DEDUCT] Insufficient wallet balance: customer={}, current={}, charge={}, setting to 0", 
                        customerId, currentWalletBalance, chargeAmount);
                newBalance = 0.0;
                chargeAmount = currentWalletBalance; // Deduct whatever is available
            } else {
                newBalance = currentWalletBalance - chargeAmount;
            }

            // Update wallet balance
            customer.setWalletbalance(newBalance);
            customer = customersRepository.save(customer);

            log.info("[WALLET-DEDUCT] Successfully deducted: customer={}, previous={}, deducted={}, new={}, session={}", 
                    customerId, previousBalance, chargeAmount, newBalance, session.getSessionId());

            // Build success DTO
            CustomerWalletUpdateDTO updateDTO = buildSuccessResponse(customer, previousBalance, chargeAmount, newBalance, session);
            
            // Publish to Kafka
            try {
                customerWalletKafkaProducer.publishWalletUpdate(updateDTO);
                log.info("[WALLET-DEDUCT-KAFKA] Published wallet update for customer: {}", customerId);
            } catch (Exception e) {
                log.error("[WALLET-DEDUCT-KAFKA] Failed to publish wallet update for customer: {}, error: {}", 
                        customerId, e.getMessage(), e);
                throw new RuntimeException(e);
            }

            return updateDTO;

        } catch (Exception e) {
            log.error("[WALLET-DEDUCT] Failed to deduct wallet balance for customer: {}, error: {}", 
                    customerId, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    /**
     * Build success response DTO
     */
    private CustomerWalletUpdateDTO buildSuccessResponse(Customers customer, Double previousBalance, 
                                                          Double deductedAmount, Double newBalance, CallSession session) {
        return CustomerWalletUpdateDTO.builder()
                .customerId(customer.getId())
                .username(customer.getUsername())
                .mobile(customer.getMobile())
                .email(customer.getEmail())
                .firstname(customer.getFirstname())
                .lastname(customer.getLastname())
                .custname(customer.getCustname())
                .previousWalletBalance(previousBalance)
                .deductedAmount(deductedAmount)
                .newWalletBalance(newBalance)
                .sessionId(session.getSessionId())
                .totalCallDurationSeconds(session.getEndTime() != null && session.getStartTime() != null 
                        ? (long) (session.getEndTime().getSecond() - session.getStartTime().getSecond()) 
                        : 0L)
                .totalCharge(deductedAmount)
                .balanceTypeUsed(session.getBalanceTypeUsed() != null ? session.getBalanceTypeUsed().name() : "MONETARY")
                .isBifurcatedCall(session.getIsBifurcatedCall())
                .monetaryUsedSeconds(session.getMonetaryConsumedUnits())
                .nonMonetaryUsedSeconds(session.getNonMonetaryConsumedUnits())
                .planId(session.getPlanId() != null ? Long.parseLong(session.getPlanId()) : null)
                .planName(null) // Can be enriched if needed
                .planType(customer.getCusttype())
                .updateTimestamp(LocalDateTime.now())
                .updateReason("CALL_TERMINATION")
                .status("SUCCESS")
                .mvnoId(customer.getMvnoId())
                .customerType(customer.getCusttype())
                .customerStatus(customer.getStatus())
                .build();
    }

    /**
     * Build skipped response (for NON_MONETARY calls)
     */
    private CustomerWalletUpdateDTO buildSkippedResponse(Customers customer, BigDecimal totalCharge, CallSession session) {
        return CustomerWalletUpdateDTO.builder()
                .customerId(customer.getId())
                .username(customer.getUsername())
                .previousWalletBalance(customer.getWalletbalance())
                .deductedAmount(0.0)
                .newWalletBalance(customer.getWalletbalance())
                .sessionId(session.getSessionId())
                .totalCharge(totalCharge.doubleValue())
                .balanceTypeUsed(session.getBalanceTypeUsed().name())
                .updateTimestamp(LocalDateTime.now())
                .updateReason("CALL_TERMINATION_NON_MONETARY")
                .status("SKIPPED")
                .customerType(customer.getCusttype())
                .build();
    }

    /**
     * Build error response DTO
     */
    private CustomerWalletUpdateDTO buildErrorResponse(String customerId, BigDecimal totalCharge, 
                                                        CallSession session, String errorReason) {
        return CustomerWalletUpdateDTO.builder()
                .customerId(Integer.parseInt(customerId))
                .sessionId(session.getSessionId())
                .totalCharge(totalCharge.doubleValue())
                .deductedAmount(0.0)
                .previousWalletBalance(null)
                .newWalletBalance(null)
                .updateTimestamp(LocalDateTime.now())
                .updateReason("CALL_TERMINATION")
                .status("FAILED")
                .build();
    }
}
