package com.telco_ocs.OCS.balanceService.service;

import com.telco_ocs.OCS.balanceService.constants.BalanceType;
import com.telco_ocs.OCS.balanceService.dto.BalanceDTO;
import com.telco_ocs.OCS.balanceService.model.Balance;
import com.telco_ocs.OCS.balanceService.repository.BalanceRepository;
import com.telco_ocs.OCS.entity.PostpaidPlan;
import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.ratingengine.constants.RatingConstants;
import com.telco_ocs.OCS.ratingengine.utils.PlanResolutionService;
import com.telco_ocs.OCS.ratingengine.utils.RegistryUtils;
import com.telco_ocs.OCS.ratingengine.utils.UnitConverter;
import com.telco_ocs.OCS.sessionManager.model.CallSession;
import com.telco_ocs.OCS.sessionManager.repository.CallSessionRepository;
import com.telco_ocs.OCS.sessionManager.services.SessionManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
@Slf4j
public class BalanceService {

    private final BalanceRepository balanceRepository;
    private final BalanceTransactionRetryUtil retryUtil;
    private final CallSessionRepository sessionRepository;
    private final SessionManager sessionManager;
    private final com.telco_ocs.OCS.repository.CustomersRepository customersRepository;
    private final BalanceContextResolver balanceContextResolver;

    @Transactional(readOnly = true)
    public Balance getBalanceEntity(String customerId, String planId) {
        return balanceContextResolver.resolveBalance(customerId, planId);
    }

    @Transactional(readOnly = true)
    public BalanceDTO getBalance(String customerId, String planId) {
        Balance balance = balanceContextResolver.resolveBalance(customerId, planId);

        BigDecimal available, reserved, consumed;
        if (PackageType.MONETARY.name().equalsIgnoreCase(balance.getActiveBalanceType())) {
            available = balance.getMonetaryAvailable();
            reserved = balance.getMonetaryReserved();
            consumed = balance.getMonetaryConsumed();
        } else {
            available = balance.getNonMonetaryAvailable();
            reserved = balance.getNonMonetaryReserved();
            consumed = balance.getNonMonetaryConsumed();
        }

        return BalanceDTO.builder()
                .customerId(balance.getCustomerId())
                .availableBalance(available)
                .reservedBalance(reserved)
                .totalConsumed(consumed)
                .balanceType(balance.getActiveBalanceType())
                .currency(balance.getCurrency())
                .quotaUnit(balance.getQuotaUnit())
                .version(balance.getVersion())
                .build();
    }

    @Transactional
    public void syncBalanceFromPlan(String customerId, String msisdn, PlanResolutionService.PlanResolutionResult planResult) {
        retryUtil.executeWithRetryVoid("syncBalanceFromPlan", () -> {
            if (planResult == null || planResult.getPlan() == null) {
                throw new RuntimeException("Plan resolution failed for customer: " + customerId);
            }

            PostpaidPlan plan = planResult.getPlan();
            String planId = String.valueOf(plan.getId());
            
            Balance balance = balanceRepository.findByCustomerIdAndPlanId(customerId, planId).orElse(null);
            
            if (balance == null) {
                balance = new Balance();
                balance.setCustomerId(customerId);
                balance.setPlanId(planId);
                balance.setMsisdn(msisdn);
                balance.setNonMonetaryConsumed(BigDecimal.ZERO);
                balance.setMonetaryConsumed(BigDecimal.ZERO);
                balance.setNonMonetaryReserved(BigDecimal.ZERO);
                balance.setMonetaryReserved(BigDecimal.ZERO);
            }

            long quota = RegistryUtils.convertToSeconds(plan.getVoiceLimit().longValue(), plan.getVoicetype().toString());
            BigDecimal nonMonetarySync = BigDecimal.valueOf(quota)
                    .subtract(balance.getNonMonetaryConsumed())
                    .subtract(balance.getNonMonetaryReserved());
            balance.setNonMonetaryAvailable(nonMonetarySync.max(BigDecimal.ZERO));
            balance.setQuotaUnit(plan.getVoicetype());

            double walletBalance = 0.0;
            try {
                com.telco_ocs.OCS.entity.Customers customer = customersRepository.findByCustomerId(Integer.parseInt(customerId));
                if (customer != null && customer.getWalletbalance() != null) {
                    walletBalance = customer.getWalletbalance();
                }
            } catch (Exception e) {
                log.warn("Failed to fetch walletBalance for customer: {}, using 0.0", customerId, e);
            }
            BigDecimal monetarySync = BigDecimal.valueOf(walletBalance)
                    .subtract(balance.getMonetaryConsumed())
                    .subtract(balance.getSmsMonetaryConsumed())
                    .subtract(balance.getMonetaryReserved());
            balance.setMonetaryAvailable(monetarySync.max(BigDecimal.ZERO));
            balance.setCurrency("INR");

            balance.setActiveBalanceType(
                balance.getNonMonetaryAvailable().compareTo(BigDecimal.ZERO) > 0 
                    ? PackageType.NON_MONETARY.name() 
                    : PackageType.MONETARY.name()
            );

            balance = balanceRepository.save(balance);
            log.info("Synced balance: customer={}, planId={}, activeType={}, walletBalance={}, version={}", 
                    customerId, planId, balance.getActiveBalanceType(), walletBalance, balance.getVersion());
        });
    }

    @Transactional
    public void reserveBalance(String customerId, String planId, BigDecimal amountToReserve, BalanceType type) {
        final BigDecimal[] amount = {amountToReserve};
        retryUtil.executeWithRetryVoid("reserveBalance", () -> {
            Balance balance = balanceContextResolver.resolveBalance(customerId, planId);

            if (type == BalanceType.MONETARY) {
                if (balance.getMonetaryAvailable().compareTo(amount[0]) < 0) {
                    if (balance.getMonetaryAvailable().compareTo(BigDecimal.ZERO) > 0) {
                        amount[0] = balance.getMonetaryAvailable();
                        log.warn("[RESERVE] Insufficient monetary balance, capping to available: customer={}, available={}",
                                customerId, amount[0]);
                    } else {
                        throw new InsufficientBalanceException(
                            "Insufficient monetary balance: customer=" + customerId + 
                            ", available=" + balance.getMonetaryAvailable() + 
                            ", required=" + amount[0]);
                    }
                }

                balance.setMonetaryAvailable(balance.getMonetaryAvailable().subtract(amount[0]));
                balance.setMonetaryReserved(balance.getMonetaryReserved().add(amount[0]));
                
            } else {
                if (balance.getNonMonetaryAvailable().compareTo(amount[0]) < 0) {
                    if (balance.getNonMonetaryAvailable().compareTo(BigDecimal.ZERO) > 0) {
                        amount[0] = balance.getNonMonetaryAvailable();
                        log.warn("[RESERVE] Insufficient non-monetary balance, capping to available: customer={}, available={}",
                                customerId, amount[0]);
                    } else {
                        throw new InsufficientBalanceException(
                            "Insufficient non-monetary balance: customer=" + customerId + 
                            ", available=" + balance.getNonMonetaryAvailable() + 
                            ", required=" + amount[0]);
                    }
                }

                balance.setNonMonetaryAvailable(balance.getNonMonetaryAvailable().subtract(amount[0]));
                balance.setNonMonetaryReserved(balance.getNonMonetaryReserved().add(amount[0]));
            }

            balance = balanceRepository.save(balance);
            
            log.info("Reserved {}: customer={}, planId={}, amount={}, version={}", 
                    type, customerId, planId, amount[0], balance.getVersion());
        });
    }

    @Transactional
    public void settleReservation(String customerId, String planId, BigDecimal consumedAmount, BigDecimal reservedAmount, int totalUsedUnits) {
        retryUtil.executeWithRetryVoid("settleReservation", () -> {
            Balance balance = balanceContextResolver.resolveBalance(customerId, planId);

            if (PackageType.MONETARY.name().equalsIgnoreCase(balance.getActiveBalanceType())) {
                BigDecimal unusedAmount = balance.getMonetaryReserved().subtract(consumedAmount);
                if (unusedAmount.compareTo(BigDecimal.ZERO) < 0) {
                    log.warn("[SETTLE] Negative unused monetary amount detected for customer {}: reserved={}, consumed={}, setting unused to 0", 
                            customerId, balance.getMonetaryReserved(), consumedAmount);
                    unusedAmount = BigDecimal.ZERO;
                }

                balance.setMonetaryReserved(BigDecimal.ZERO);
                balance.setMonetaryConsumed(balance.getMonetaryConsumed().add(consumedAmount));
                
                if (unusedAmount.compareTo(BigDecimal.ZERO) > 0) {
                    balance.setMonetaryAvailable(balance.getMonetaryAvailable().add(unusedAmount));
                }

                balance = balanceRepository.save(balance);
                log.info("[SETTLE] MONETARY: customer={}, planId={}, consumed={}, refunded={}, version={}", 
                        customerId, planId, consumedAmount, unusedAmount, balance.getVersion());
                
            } else {
                BigDecimal usedUnits = BigDecimal.valueOf(totalUsedUnits);
                
                BigDecimal unusedUnits = balance.getNonMonetaryReserved().subtract(usedUnits);
                if (unusedUnits.compareTo(BigDecimal.ZERO) < 0) {
                    log.warn("[SETTLE] Negative unused non-monetary units detected for customer {}: reserved={}, used={}, setting unused to 0", 
                            customerId, balance.getNonMonetaryReserved(), usedUnits);
                    unusedUnits = BigDecimal.ZERO;
                }

                balance.setNonMonetaryReserved(BigDecimal.ZERO);
                balance.setNonMonetaryConsumed(balance.getNonMonetaryConsumed().add(usedUnits));
                
                if (unusedUnits.compareTo(BigDecimal.ZERO) > 0) {
                    balance.setNonMonetaryAvailable(balance.getNonMonetaryAvailable().add(unusedUnits));
                }

                balance = balanceRepository.save(balance);
                log.info("[SETTLE] NON_MONETARY: customer={}, planId={}, consumedUnits={}, refundedUnits={}, version={}", 
                        customerId, planId, totalUsedUnits, unusedUnits, balance.getVersion());
            }
        });
    }

    @Transactional
    public void settleOnNonMonetaryBalance(String customerId, String planId, int totalUsedUnits, CallSession session){
        retryUtil.executeWithRetryVoid("settleOnNonMonetaryBalance", () -> {
            Balance balance = balanceContextResolver.resolveBalance(customerId, planId);
            Boolean hasNonMonetaryPulseBasedReservationAllowed = hasNonMonetaryReservationAllowed(session.getNonMonetaryPulseValue(), session.getNonMonetaryPulseUnit(), session.getNonMonetaryRoundingMode());
            BigDecimal usedUnits = BigDecimal.valueOf(totalUsedUnits);
            long pulses;

            if(hasNonMonetaryPulseBasedReservationAllowed) {
                // Calculate actual deduction with pulse rounding
                BigDecimal usedInPulseUnit = UnitConverter.convertSecondsToTimeUnit(
                        usedUnits, session.getNonMonetaryPulseUnit());

                pulses = UnitConverter.calculateTimePulses(
                        usedInPulseUnit,
                        BigDecimal.valueOf(session.getNonMonetaryPulseValue()),
                        session.getNonMonetaryRoundingMode());
                usedUnits = BigDecimal.valueOf(RegistryUtils.convertToSeconds(pulses * session.getNonMonetaryPulseValue(), session.getNonMonetaryPulseUnit()));
            }

            BigDecimal unusedUnits = balance.getNonMonetaryReserved().subtract(usedUnits).max(BigDecimal.ZERO);
            if (unusedUnits.compareTo(BigDecimal.ZERO) < 0) {
                log.warn("[SETTLE] Negative unused units detected for customer {}: reserved={}, used={}, setting unused to 0", 
                        customerId, balance.getNonMonetaryReserved(), usedUnits);
                unusedUnits = BigDecimal.ZERO;
            }
            
            balance.setNonMonetaryReserved(BigDecimal.ZERO);
            balance.setNonMonetaryConsumed(balance.getNonMonetaryConsumed().add(usedUnits));
            
            if (unusedUnits.compareTo(BigDecimal.ZERO) > 0) balance.setNonMonetaryAvailable(balance.getNonMonetaryAvailable().add(unusedUnits));
            
            balance = balanceRepository.save(balance);
            log.info("[SETTLE] NON_MONETARY only: customer={}, planId={}, consumedUnits={}, refundedUnits={}, version={}", 
                    customerId, planId, totalUsedUnits, unusedUnits, balance.getVersion());
        });
    }

    @Transactional
    public void releaseReservation(String customerId, String planId, BigDecimal amountToReserve) {
        final BigDecimal[] amount = {amountToReserve};
        retryUtil.executeWithRetryVoid("releaseReservation", () -> {
            Balance balance = balanceContextResolver.resolveBalance(customerId, planId);

            if (PackageType.MONETARY.name().equalsIgnoreCase(balance.getActiveBalanceType())) {
                if (balance.getMonetaryReserved().compareTo(amount[0]) < 0) {
                    log.warn("[RELEASE] Attempting to release more monetary than reserved for customer {}: reserved={}, releasing={}, capping at reserved amount",
                            customerId, balance.getMonetaryReserved(), amount[0]);
                    amount[0] = balance.getMonetaryReserved();
                }

                balance.setMonetaryReserved(balance.getMonetaryReserved().subtract(amount[0]));
                balance.setMonetaryAvailable(balance.getMonetaryAvailable().add(amount[0]));

                balance = balanceRepository.save(balance);
                log.info("[RELEASE] MONETARY: customer={}, planId={}, amount={}, version={}",
                        customerId, planId, amount[0], balance.getVersion());

            } else {
                if (balance.getNonMonetaryReserved().compareTo(amount[0]) < 0) {
                    log.warn("[RELEASE] Attempting to release more non-monetary than reserved for customer {}: reserved={}, releasing={}, capping at reserved amount",
                            customerId, balance.getNonMonetaryReserved(), amount[0]);
                    amount[0] = balance.getNonMonetaryReserved();
                }

                balance.setNonMonetaryReserved(balance.getNonMonetaryReserved().subtract(amount[0]));
                balance.setNonMonetaryAvailable(balance.getNonMonetaryAvailable().add(amount[0]));

                balance = balanceRepository.save(balance);
                log.info("[RELEASE] NON_MONETARY: customer={}, planId={}, amount={}, version={}",
                        customerId, planId, amount[0], balance.getVersion());
            }
        });
    }

    @Transactional
    public void syncSmsBalanceFromPlan(String customerId, String msisdn, PlanResolutionService.PlanResolutionResult planResult) {
        retryUtil.executeWithRetryVoid("syncSmsBalanceFromPlan", () -> {
            if (planResult == null || planResult.getPlan() == null)
                throw new RuntimeException("SMS plan resolution failed for customer: " + customerId);

            PostpaidPlan plan = planResult.getPlan();
            String planId = String.valueOf(plan.getId());

            Balance balance = balanceRepository.findByCustomerIdAndPlanId(customerId, planId).orElse(null);
            if (balance == null) {
                balance = new Balance();
                balance.setCustomerId(customerId);
                balance.setPlanId(planId);
                balance.setMsisdn(msisdn);
                balance.setNonMonetaryConsumed(BigDecimal.ZERO);
                balance.setMonetaryConsumed(BigDecimal.ZERO);
                balance.setNonMonetaryReserved(BigDecimal.ZERO);
                balance.setMonetaryReserved(BigDecimal.ZERO);
                balance.setSmsNonMonetaryConsumed(BigDecimal.ZERO);
                balance.setSmsMonetaryConsumed(BigDecimal.ZERO);
                balance.setActiveBalanceType(com.telco_ocs.OCS.enums.PackageType.NON_MONETARY.name());
            }

            long smsQuota = plan.getSmstype() != null ? plan.getSmsLimit() : 0L;
            balance.setSmsNonMonetaryAvailable(
                BigDecimal.valueOf(smsQuota).subtract(balance.getSmsNonMonetaryConsumed())
            );

            double walletBalance = 0.0;
            try {
                com.telco_ocs.OCS.entity.Customers customer = customersRepository.findByCustomerId(Integer.parseInt(customerId));
                if (customer != null && customer.getWalletbalance() != null)
                    walletBalance = customer.getWalletbalance();
            } catch (Exception e) {
                log.warn("Failed to fetch walletBalance for SMS customer: {}", customerId, e);
            }

            balance.setMonetaryAvailable(
                BigDecimal.valueOf(walletBalance)
                        .subtract(balance.getMonetaryConsumed())
                        .subtract(balance.getSmsMonetaryConsumed())
                        .subtract(balance.getMonetaryReserved())
                        .max(BigDecimal.ZERO)
            );
            balance.setCurrency("INR");
            balance.setActiveSmsBalanceType(
                balance.getSmsNonMonetaryAvailable().compareTo(BigDecimal.ZERO) > 0
                    ? com.telco_ocs.OCS.enums.PackageType.NON_MONETARY.name()
                    : com.telco_ocs.OCS.enums.PackageType.MONETARY.name()
            );

            balance = balanceRepository.save(balance);
            log.info("Synced SMS balance: customer={}, planId={}, activeSmsType={}, smsQuota={}",
                    customerId, planId, balance.getActiveSmsBalanceType(), smsQuota);
        });
    }

    @Transactional
    public void settleSmsBalance(String customerId, String planId, BigDecimal charge, com.telco_ocs.OCS.enums.PackageType balanceType, int count) {
        retryUtil.executeWithRetryVoid("settleSmsBalance", () -> {
            Balance balance = balanceContextResolver.resolveBalance(customerId, planId);
            if (com.telco_ocs.OCS.enums.PackageType.NON_MONETARY == balanceType) {
                BigDecimal units = BigDecimal.valueOf(count);
                if (balance.getSmsNonMonetaryAvailable().compareTo(units) < 0)
                    throw new RuntimeException("Insufficient SMS non-monetary balance for customer: " + customerId);
                balance.setSmsNonMonetaryAvailable(balance.getSmsNonMonetaryAvailable().subtract(units));
                balance.setSmsNonMonetaryConsumed(balance.getSmsNonMonetaryConsumed().add(units));
                log.info("[SMS-SETTLE] NON_MONETARY: customer={}, planId={}, count={}, remaining={}",
                        customerId, planId, count, balance.getSmsNonMonetaryAvailable());
            } else {
                if (balance.getMonetaryAvailable().compareTo(charge) < 0)
                    throw new RuntimeException("Insufficient SMS monetary balance for customer: " + customerId);
                balance.setMonetaryAvailable(balance.getMonetaryAvailable().subtract(charge));
                balance.setSmsMonetaryConsumed(balance.getSmsMonetaryConsumed().add(charge));
                log.info("[SMS-SETTLE] MONETARY: customer={}, planId={}, count={}, charge={}, remaining={}",
                        customerId, planId, count, charge, balance.getMonetaryAvailable());
            }
            balanceRepository.save(balance);
        });
    }

    @Transactional
    public void refundSmsBalance(String customerId, String planId, BigDecimal charge, com.telco_ocs.OCS.enums.PackageType balanceType, int count) {
        retryUtil.executeWithRetryVoid("refundSmsBalance", () -> {
            Balance balance = balanceContextResolver.resolveBalance(customerId, planId);
            if (com.telco_ocs.OCS.enums.PackageType.NON_MONETARY == balanceType) {
                BigDecimal units = BigDecimal.valueOf(count);
                balance.setSmsNonMonetaryAvailable(balance.getSmsNonMonetaryAvailable().add(units));
                balance.setSmsNonMonetaryConsumed(balance.getSmsNonMonetaryConsumed().subtract(units).max(BigDecimal.ZERO));
                log.info("[SMS-REFUND] NON_MONETARY: customer={}, planId={}, count={}, restored={}",
                        customerId, planId, count, balance.getSmsNonMonetaryAvailable());
            } else {
                balance.setMonetaryAvailable(balance.getMonetaryAvailable().add(charge));
                balance.setSmsMonetaryConsumed(balance.getSmsMonetaryConsumed().subtract(charge).max(BigDecimal.ZERO));
                log.info("[SMS-REFUND] MONETARY: customer={}, planId={}, count={}, refunded={}, restored={}",
                        customerId, planId, count, charge, balance.getMonetaryAvailable());
            }
            balanceRepository.save(balance);
        });
    }

    @Transactional
    public Balance atomicUpdateForBalanceAndSession(String customerId, String planId) {
        return retryUtil.executeWithRetry("atomicUpdateForBalanceAndSession", () -> {
            Balance balance = balanceContextResolver.resolveBalance(customerId, planId);

            balance.setNonMonetaryReserved(BigDecimal.ZERO);
            balance.setMonetaryReserved(BigDecimal.ZERO);
            
            balance.setActiveBalanceType(PackageType.MONETARY.name());
            
            balance = balanceRepository.save(balance);
            return balance;
        });
    }

    private int convertMonetaryToSeconds(BigDecimal monetaryAmount, BigDecimal ratePerMinute) {
        if (ratePerMinute == null || ratePerMinute.compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("Invalid rate per minute: {}, using MIN_GRANTED_UNITS", ratePerMinute);
            return RatingConstants.MIN_GRANTED_UNITS;
        }
        BigDecimal totalMinutes = monetaryAmount.divide(ratePerMinute, 2, java.math.RoundingMode.HALF_UP);
        int totalSeconds = totalMinutes.multiply(BigDecimal.valueOf(60)).intValue();
        log.info("Converted monetary {} to {} seconds at rate {} per minute", monetaryAmount, totalSeconds, ratePerMinute);
        return totalSeconds;
    }

    private Boolean hasNonMonetaryReservationAllowed(Integer pulseValue, String pulseUnit, String roundingMode){
        return pulseValue != null && pulseValue > 0 && pulseUnit != null && !pulseUnit.isEmpty() && roundingMode != null && !roundingMode.isEmpty();
    }
}
