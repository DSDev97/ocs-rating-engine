package com.telco_ocs.OCS.sessionManager.repository;

import com.telco_ocs.OCS.enums.SessionState;
import com.telco_ocs.OCS.sessionManager.model.CallSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface CallSessionRepository extends JpaRepository<CallSession, Long> {

    @Query("SELECT cs FROM CallSession cs WHERE cs.sessionState = :state " +
            "AND cs.lastUpdateTime < :timeout")
    List<CallSession> findStaleSessions(SessionState state, LocalDateTime timeout);

    /**
     * Find session by session ID
     */
    Optional<CallSession> findBySessionId(String sessionId);

    /**
     * Find all active sessions for a subscriber
     */
    @Query("SELECT cs FROM CallSession cs " +
            "WHERE cs.customerId = :subscriberId " +
            "AND cs.sessionState = 'ACTIVE'")
    List<CallSession> findActiveSessionsBySubscriber(@Param("subscriberId") String subscriberId);

    /**
     * Find sessions by state
     */
    @Query("SELECT cs FROM CallSession cs WHERE cs.sessionState = :state")
    List<CallSession> findBySessionState(@Param("state") String state);

    /**
     * Find stale sessions (for cleanup)
     */
    @Query("SELECT cs FROM CallSession cs " +
            "WHERE cs.sessionState = 'ACTIVE' " +
            "AND cs.lastUpdateTime < :timeout")
    List<CallSession> findStaleSessions(@Param("timeout") LocalDateTime timeout);

    /**
     * Count active sessions
     */
    @Query("SELECT COUNT(cs) FROM CallSession cs WHERE cs.sessionState = 'ACTIVE'")
    long countActiveSessions();

    /**
     * Count sessions by state
     */
    @Query("SELECT COUNT(cs) FROM CallSession cs WHERE cs.sessionState = :state")
    long countBySessionState(@Param("state") SessionState state);

    /**
     * Sum reserved amounts
     */
    @Query("SELECT SUM(cs.reservedAmount) FROM CallSession cs")
    java.math.BigDecimal sumReservedAmount();

    /**
     * Sum consumed amounts
     */
    @Query("SELECT SUM(cs.consumedAmount) FROM CallSession cs")
    java.math.BigDecimal sumConsumedAmount();

    /**
     * Sum total charges
     */
    @Query("SELECT SUM(cs.totalCharge) FROM CallSession cs")
    java.math.BigDecimal sumTotalCharges();

    /**
     * Sum granted units
     */
    @Query("SELECT SUM(cs.grantedUnits) FROM CallSession cs")
    Long sumGrantedUnits();

    /**
     * Sum consumed units
     */
    @Query("SELECT SUM(cs.consumedUnits) FROM CallSession cs")
    Long sumConsumedUnits();

    /**
     * Average call duration
     */
    @Query("SELECT AVG(cs.consumedUnits) FROM CallSession cs WHERE cs.sessionState = 'TERMINATED'")
    Double averageCallDuration();

    /**
     * Find sessions by rate package (for analytics)
     */
    @Query("SELECT cs FROM CallSession cs WHERE cs.ratePackageId = :ratePackageId")
    List<CallSession> findByRatePackageId(@Param("ratePackageId") Long ratePackageId);
}
