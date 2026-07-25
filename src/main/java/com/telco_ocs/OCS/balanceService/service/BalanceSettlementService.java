package com.telco_ocs.OCS.balanceService.service;

import com.telco_ocs.OCS.balanceService.model.Balance;
import com.telco_ocs.OCS.balanceService.repository.BalanceRepository;
import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.ratingengine.utils.RegistryUtils;
import com.telco_ocs.OCS.ratingengine.utils.UnitConverter;
import com.telco_ocs.OCS.sessionManager.model.CallSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
@Slf4j
public class BalanceSettlementService {

    private final BalanceRepository balanceRepository;
    private final BalanceTransactionRetryUtil retryUtil;
    private final BalanceContextResolver balanceContextResolver;

    @Transactional
    public void settleBalance(String customerId, String planId, BigDecimal consumedAmount, int totalUsedUnits,
                              PackageType balanceTypeUsed, boolean isBifurcated, int nonMonetaryUnits, CallSession session) {
        retryUtil.executeWithRetryVoid("settleBalance", () -> {
            Balance balance = balanceContextResolver.resolveBalance(customerId, planId);
            Boolean hasNonMonetaryPulseBasedReservationAllowed = hasNonMonetaryReservationAllowed(session.getNonMonetaryPulseValue(), session.getNonMonetaryPulseUnit(), session.getNonMonetaryRoundingMode());

            if (isBifurcated) {
                int monetaryUnits = totalUsedUnits - nonMonetaryUnits;

                BigDecimal spendable = balance.getMonetaryReserved().add(balance.getMonetaryAvailable());
                BigDecimal effectiveConsumed = consumedAmount.min(spendable);
                if (effectiveConsumed.compareTo(consumedAmount) < 0) {
                    log.warn("[SETTLE] BIFURCATED charge capped: customer={}, planId={}, requested={}, capped={}, reserved={}, available={}",
                            customerId, planId, consumedAmount, effectiveConsumed, balance.getMonetaryReserved(), balance.getMonetaryAvailable());
                }

                // consume from reserved first, then from available
                BigDecimal fromReserved = effectiveConsumed.min(balance.getMonetaryReserved());
                BigDecimal fromAvailable = effectiveConsumed.subtract(fromReserved);

                balance.setMonetaryReserved(balance.getMonetaryReserved().subtract(fromReserved));
                balance.setMonetaryAvailable(balance.getMonetaryAvailable().subtract(fromAvailable));
                balance.setMonetaryConsumed(balance.getMonetaryConsumed().add(effectiveConsumed));

                balance = balanceRepository.save(balance);
                log.info("[SETTLE] BIFURCATED: customer={}, planId={}, nonMonetary={}s, monetary={}s, charge={}, version={}",
                        customerId, planId, nonMonetaryUnits, monetaryUnits, effectiveConsumed, balance.getVersion());

            } else if (PackageType.MONETARY == balanceTypeUsed) {

                BigDecimal spendable = balance.getMonetaryReserved().add(balance.getMonetaryAvailable());
                BigDecimal effectiveConsumed = consumedAmount.min(spendable);
                if (effectiveConsumed.compareTo(consumedAmount) < 0) {
                    log.warn("[SETTLE] MONETARY charge capped: customer={}, planId={}, requested={}, capped={}, reserved={}, available={}",
                            customerId, planId, consumedAmount, effectiveConsumed, balance.getMonetaryReserved(), balance.getMonetaryAvailable());
                }

                // consume from reserved first, then from available
                BigDecimal fromReserved = effectiveConsumed.min(balance.getMonetaryReserved());
                BigDecimal fromAvailable = effectiveConsumed.subtract(fromReserved);

                balance.setMonetaryReserved(balance.getMonetaryReserved().subtract(fromReserved));
                balance.setMonetaryAvailable(balance.getMonetaryAvailable().subtract(fromAvailable));
                balance.setMonetaryConsumed(balance.getMonetaryConsumed().add(effectiveConsumed));

                balance = balanceRepository.save(balance);
                log.info("[SETTLE] MONETARY: customer={}, planId={}, consumed={}, version={}",
                        customerId, planId, effectiveConsumed, balance.getVersion());

            } else {
                BigDecimal usedUnits = BigDecimal.valueOf(totalUsedUnits);
                if(hasNonMonetaryPulseBasedReservationAllowed) {
                    // Calculate actual deduction with pulse rounding
                    BigDecimal usedInPulseUnit = UnitConverter.convertSecondsToTimeUnit(
                            usedUnits, session.getNonMonetaryPulseUnit());

                    long pulses = UnitConverter.calculateTimePulses(
                            usedInPulseUnit,
                            BigDecimal.valueOf(session.getNonMonetaryPulseValue()),
                            session.getNonMonetaryRoundingMode());
                    usedUnits = BigDecimal.valueOf(RegistryUtils.convertToSeconds(pulses * session.getNonMonetaryPulseValue(), session.getNonMonetaryPulseUnit()));
                }

                BigDecimal unusedUnits = balance.getNonMonetaryReserved().subtract(usedUnits).max(BigDecimal.ZERO);
                if (unusedUnits.compareTo(BigDecimal.ZERO) < 0) {
                    log.warn("[SETTLE] Negative unused non-monetary for customer {}: planId={}, reserved={}, used={}, setting unused to 0",
                            customerId, planId, balance.getNonMonetaryReserved(), usedUnits);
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

    private Boolean hasNonMonetaryReservationAllowed(Integer pulseValue, String pulseUnit, String roundingMode){
        return pulseValue != null && pulseValue > 0 && pulseUnit != null && !pulseUnit.isEmpty() && roundingMode != null && !roundingMode.isEmpty();
    }
}
