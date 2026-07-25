package com.telco_ocs.OCS.ratingengine.repos;

import com.telco_ocs.OCS.ratingengine.model.AAARecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import javax.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface AAARecordRepository extends JpaRepository<AAARecord, Long> {

    List<AAARecord> findByProcessingStatus(String processingStatus);

    List<AAARecord> findByCustomerIdAndProcessingStatus(Integer customerId, String processingStatus);

    List<AAARecord> findBySessionStartTimeBetween(LocalDateTime startTime, LocalDateTime endTime);

    @Query("SELECT a FROM AAARecord a WHERE a.processingStatus = :status AND a.createdDate < :beforeDate")
    List<AAARecord> findPendingRecordsOlderThan(@Param("status") String status, @Param("beforeDate") LocalDateTime beforeDate);

    @Query("SELECT a FROM AAARecord a WHERE a.customerId = :customerId AND a.sessionStartTime BETWEEN :startTime AND :endTime")
    List<AAARecord> findByCustomerIdAndTimeRange(@Param("customerId") Integer customerId, 
                                                @Param("startTime") LocalDateTime startTime, 
                                                @Param("endTime") LocalDateTime endTime);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT COUNT(a) FROM AAARecord a WHERE a.processingStatus = :status")
    Long countByProcessingStatus(@Param("status") String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM AAARecord a WHERE a.sessionId = :sessionId")
    AAARecord findBySessionId(@Param("sessionId") String sessionId);

    boolean existsBySessionId(String sessionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM AAARecord a WHERE a.acctStatusType = :statusType AND a.processingStatus = :processingStatus")
    List<AAARecord> findByAcctStatusTypeAndProcessingStatus(@Param("statusType") String statusType, 
                                                           @Param("processingStatus") String processingStatus);
} 
