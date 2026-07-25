package com.telco_ocs.OCS.controller;

import com.telco_ocs.OCS.Constants.UrlConstants;
import com.telco_ocs.OCS.sessionManager.dto.SessionStatisticsDTO;
import com.telco_ocs.OCS.sessionManager.dto.SessionTrackingDTO;
import com.telco_ocs.OCS.sessionManager.services.SessionStatisticsService;
import com.telco_ocs.OCS.sessionManager.services.SessionTrackingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(path= UrlConstants.BASE_API_URL+"/api/statistics")
@RequiredArgsConstructor
@Slf4j
public class SessionStatisticsController {

    private final SessionStatisticsService statisticsService;
    private final SessionTrackingService trackingService;

    @GetMapping
    public ResponseEntity<SessionStatisticsDTO> getStatistics() {
        log.info("Fetching session statistics");
        SessionStatisticsDTO stats = statisticsService.getStatistics();
        return ResponseEntity.ok(stats);
    }

    @GetMapping("/session/{sessionId}")
    public ResponseEntity<SessionTrackingDTO> getSessionTracking(@PathVariable String sessionId) {
        log.info("Fetching tracking for session: {}", sessionId);
        return trackingService.getSessionTracking(sessionId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/reset")
    public ResponseEntity<String> resetStatistics() {
        log.info("Resetting session statistics");
        statisticsService.reset();
        return ResponseEntity.ok("Statistics reset successfully");
    }
}
