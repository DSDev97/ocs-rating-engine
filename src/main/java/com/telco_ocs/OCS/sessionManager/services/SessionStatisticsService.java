package com.telco_ocs.OCS.sessionManager.services;

import com.telco_ocs.OCS.enums.SessionState;
import com.telco_ocs.OCS.sessionManager.dto.SessionStatisticsDTO;
import com.telco_ocs.OCS.sessionManager.repository.CallSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicLong;

@Service
@RequiredArgsConstructor
@Slf4j
public class SessionStatisticsService {

    private final CallSessionRepository sessionRepository;

    // CCR-Initial counters
    private final AtomicLong totalInitialRequests = new AtomicLong(0);
    private final AtomicLong successfulInitialRequests = new AtomicLong(0);
    private final AtomicLong failedInitialRequests = new AtomicLong(0);

    // CCR-Update counters
    private final AtomicLong totalUpdateRequests = new AtomicLong(0);
    private final AtomicLong successfulUpdateRequests = new AtomicLong(0);
    private final AtomicLong failedUpdateRequests = new AtomicLong(0);
    private final AtomicLong reauthTriggered = new AtomicLong(0);
    private final AtomicLong reratingTriggered = new AtomicLong(0);

    // CCR-Terminate counters
    private final AtomicLong totalTerminateRequests = new AtomicLong(0);
    private final AtomicLong successfulTerminateRequests = new AtomicLong(0);
    private final AtomicLong failedTerminateRequests = new AtomicLong(0);

    // Error counters
    private final AtomicLong insufficientBalanceErrors = new AtomicLong(0);
    private final AtomicLong subscriberNotFoundErrors = new AtomicLong(0);
    private final AtomicLong planNotFoundErrors = new AtomicLong(0);
    private final AtomicLong internalErrors = new AtomicLong(0);

    // CCR-Initial tracking
    public void recordInitialRequest() {
        totalInitialRequests.incrementAndGet();
    }

    public void recordInitialSuccess() {
        successfulInitialRequests.incrementAndGet();
    }

    public void recordInitialFailure() {
        failedInitialRequests.incrementAndGet();
    }

    // CCR-Update tracking
    public void recordUpdateRequest() {
        totalUpdateRequests.incrementAndGet();
    }

    public void recordUpdateSuccess() {
        successfulUpdateRequests.incrementAndGet();
    }

    public void recordUpdateFailure() {
        failedUpdateRequests.incrementAndGet();
    }

    public void recordReauth() {
        reauthTriggered.incrementAndGet();
    }

    public void recordRerating() {
        reratingTriggered.incrementAndGet();
    }

    // CCR-Terminate tracking
    public void recordTerminateRequest() {
        totalTerminateRequests.incrementAndGet();
    }

    public void recordTerminateSuccess() {
        successfulTerminateRequests.incrementAndGet();
    }

    public void recordTerminateFailure() {
        failedTerminateRequests.incrementAndGet();
    }

    // Error tracking
    public void recordInsufficientBalance() {
        insufficientBalanceErrors.incrementAndGet();
    }

    public void recordSubscriberNotFound() {
        subscriberNotFoundErrors.incrementAndGet();
    }

    public void recordPlanNotFound() {
        planNotFoundErrors.incrementAndGet();
    }

    public void recordInternalError() {
        internalErrors.incrementAndGet();
    }

    public SessionStatisticsDTO getStatistics() {
        long activeSessions = sessionRepository.countActiveSessions();
        long terminatedSessions = sessionRepository.countBySessionState(SessionState.TERMINATED);
        long totalSessions = sessionRepository.count();

        BigDecimal totalReserved = sessionRepository.sumReservedAmount();
        BigDecimal totalConsumed = sessionRepository.sumConsumedAmount();
        BigDecimal totalCharges = sessionRepository.sumTotalCharges();
        Long totalGranted = sessionRepository.sumGrantedUnits();
        Long totalConsumedUnits = sessionRepository.sumConsumedUnits();
        Double avgDuration = sessionRepository.averageCallDuration();

        return SessionStatisticsDTO.builder()
                .totalInitialRequests(totalInitialRequests.get())
                .successfulInitialRequests(successfulInitialRequests.get())
                .failedInitialRequests(failedInitialRequests.get())
                .totalUpdateRequests(totalUpdateRequests.get())
                .successfulUpdateRequests(successfulUpdateRequests.get())
                .failedUpdateRequests(failedUpdateRequests.get())
                .reauthTriggered(reauthTriggered.get())
                .reratingTriggered(reratingTriggered.get())
                .totalTerminateRequests(totalTerminateRequests.get())
                .successfulTerminateRequests(successfulTerminateRequests.get())
                .failedTerminateRequests(failedTerminateRequests.get())
                .activeSessions(activeSessions)
                .terminatedSessions(terminatedSessions)
                .totalSessions(totalSessions)
                .totalReservedAmount(totalReserved != null ? totalReserved : BigDecimal.ZERO)
                .totalConsumedAmount(totalConsumed != null ? totalConsumed : BigDecimal.ZERO)
                .totalCharges(totalCharges != null ? totalCharges : BigDecimal.ZERO)
                .totalGrantedUnits(totalGranted != null ? totalGranted : 0L)
                .totalConsumedUnits(totalConsumedUnits != null ? totalConsumedUnits : 0L)
                .averageCallDuration(avgDuration != null ? avgDuration : 0.0)
                .insufficientBalanceErrors(insufficientBalanceErrors.get())
                .subscriberNotFoundErrors(subscriberNotFoundErrors.get())
                .planNotFoundErrors(planNotFoundErrors.get())
                .internalErrors(internalErrors.get())
                .build();
    }

    public void reset() {
        totalInitialRequests.set(0);
        successfulInitialRequests.set(0);
        failedInitialRequests.set(0);
        totalUpdateRequests.set(0);
        successfulUpdateRequests.set(0);
        failedUpdateRequests.set(0);
        reauthTriggered.set(0);
        reratingTriggered.set(0);
        totalTerminateRequests.set(0);
        successfulTerminateRequests.set(0);
        failedTerminateRequests.set(0);
        insufficientBalanceErrors.set(0);
        subscriberNotFoundErrors.set(0);
        planNotFoundErrors.set(0);
        internalErrors.set(0);
        log.info("Statistics reset successfully");
    }
}
