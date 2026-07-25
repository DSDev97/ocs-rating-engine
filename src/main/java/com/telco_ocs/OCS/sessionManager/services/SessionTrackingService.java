package com.telco_ocs.OCS.sessionManager.services;

import com.telco_ocs.OCS.sessionManager.dto.SessionEventDTO;
import com.telco_ocs.OCS.sessionManager.dto.SessionTrackingDTO;
import com.telco_ocs.OCS.sessionManager.model.CallSession;
import com.telco_ocs.OCS.sessionManager.repository.CallSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
@Slf4j
public class SessionTrackingService {

    private final CallSessionRepository sessionRepository;
    private final Map<String, List<SessionEventDTO>> sessionEvents = new ConcurrentHashMap<>();

    public void recordEvent(String sessionId, String eventType, Integer grantedUnits, 
                           Integer consumedUnits, BigDecimal reservedAmount, 
                           BigDecimal consumedAmount, String ratePerMinute, 
                           String timeOfDay, String details) {
        
        SessionEventDTO event = SessionEventDTO.builder()
                .eventType(eventType)
                .timestamp(LocalDateTime.now())
                .grantedUnits(grantedUnits)
                .consumedUnits(consumedUnits)
                .reservedAmount(reservedAmount)
                .consumedAmount(consumedAmount)
                .ratePerMinute(ratePerMinute)
                .timeOfDay(timeOfDay)
                .details(details)
                .build();
        
        sessionEvents.computeIfAbsent(sessionId, k -> new ArrayList<>()).add(event);
        log.debug("Recorded {} event for session: {}", eventType, sessionId);
    }

    public Optional<SessionTrackingDTO> getSessionTracking(String sessionId) {
        Optional<CallSession> sessionOpt = sessionRepository.findBySessionId(sessionId);
        
        if (!sessionOpt.isPresent()) {
            return Optional.empty();
        }
        
        CallSession session = sessionOpt.get();
        List<SessionEventDTO> events = sessionEvents.getOrDefault(sessionId, new ArrayList<>());
        
        Integer remainingUnits = session.getGrantedUnits() - session.getConsumedUnits();
        Double usagePercentage = session.getGrantedUnits() > 0 
                ? (session.getConsumedUnits() * 100.0) / session.getGrantedUnits() 
                : 0.0;
        
        Long durationSeconds = null;
        if (session.getEndTime() != null) {
            durationSeconds = Duration.between(session.getStartTime(), session.getEndTime()).getSeconds();
        } else if (session.getStartTime() != null) {
            durationSeconds = Duration.between(session.getStartTime(), LocalDateTime.now()).getSeconds();
        }
        
        return Optional.of(SessionTrackingDTO.builder()
                .sessionId(session.getSessionId())
                .customerId(session.getCustomerId())
                .msisdn(session.getMsisdn())
                .calledNumber(session.getCalledNumber())
                .sessionState(session.getSessionState())
                .status(session.getStatus().name())
                .serviceType(session.getServiceType())
                .reservedAmount(session.getReservedAmount())
                .consumedAmount(session.getConsumedAmount())
                .totalCharge(session.getTotalCharge())
                .ratePerMinute(session.getRatePerMinute())
                .grantedUnits(session.getGrantedUnits())
                .consumedUnits(session.getConsumedUnits())
                .remainingUnits(remainingUnits)
                .usagePercentage(usagePercentage)
                .reauthCount(session.getReauthCount())
                .lastReauthAt(session.getLastReauthAt())
                .ratePackageId(session.getRatePackageId())
                .destinationZone(session.getZone())
                .timeOfDay(session.getRatingContext() != null ? session.getRatingContext().getTimeOfDay() : null)
                .balanceTypeUsed(session.getBalanceTypeUsed())
                .startTime(session.getStartTime())
                .lastUpdateTime(session.getLastUpdateTime())
                .endTime(session.getEndTime())
                .durationSeconds(durationSeconds)
                .events(events)
                .build());
    }

    public void clearSessionEvents(String sessionId) {
        sessionEvents.remove(sessionId);
        log.debug("Cleared events for session: {}", sessionId);
    }
}
