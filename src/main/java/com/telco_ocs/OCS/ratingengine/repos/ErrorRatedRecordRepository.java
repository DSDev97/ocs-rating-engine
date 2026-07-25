package com.telco_ocs.OCS.ratingengine.repos;

import com.telco_ocs.OCS.ratingengine.model.ErrorRatedRecord;
import feign.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ErrorRatedRecordRepository extends JpaRepository<ErrorRatedRecord, Long> {

    /**
     * Find all ERROR records ordered by  error rated date (descending)
     * Used for polling and batch processing
     */
    @Query("SELECT e FROM ErrorRatedRecord e ORDER BY e.errorRatedDate DESC")
    Page<ErrorRatedRecord> findAllOrderByErrorRatedDateDesc(Pageable pageable);

    /**
     * Find ERROR records by original error message containing pattern
     * Useful for grouping by error type
     */
    List<ErrorRatedRecord> findByErrorMessageContainingOrderByErrorRatedDateDesc(String errorPattern);

    /**
     * Find ERROR records for a specific customer
     */
    Page<ErrorRatedRecord> findByCustomerIdOrderByErrorRatedDateDesc(Integer customerId, Pageable pageable);

    /**
     * Find ERROR records within date range
     */
    @Query("SELECT e FROM ErrorRatedRecord e WHERE e.errorRatedDate BETWEEN :startDate AND :endDate ORDER BY e.errorRatedDate DESC")
    Page<ErrorRatedRecord> findByErrorDateRange(
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            Pageable pageable);

    /**
     * Count total ERROR records
     */
    long count();

    /**
     * Count ERROR records by error message pattern
     */
    @Query("SELECT COUNT(e) FROM ErrorRatedRecord e WHERE e.errorMessage LIKE %:pattern%")
    long countByErrorPattern(@Param("pattern") String pattern);

    /**
     * Find ERROR record by AAA record ID (should be unique)
     */
    Optional<ErrorRatedRecord> findByAaaRecordId(Long aaaRecordId);

    /**
     * Find ERROR records by NAS IP
     */
    @Query("SELECT e FROM ErrorRatedRecord e WHERE e.nasIp = :nasIp ORDER BY e.errorRatedDate DESC")
    Page<ErrorRatedRecord> findByNasIp(
            @Param("nasIp") String nasIp,
            Pageable pageable);

    /**
     * Find ERROR records by session ID
     */
    Optional<ErrorRatedRecord> findBySessionId(String sessionId);

    @Query("SELECT DISTINCT e.username FROM ErrorRatedRecord e WHERE e.status LIKE ''")
    List<String> findDistinctUsernames();

}
