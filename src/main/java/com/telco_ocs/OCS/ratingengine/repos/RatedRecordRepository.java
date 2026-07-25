package com.telco_ocs.OCS.ratingengine.repos;

import com.telco_ocs.OCS.ratingengine.model.RatedRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface RatedRecordRepository extends JpaRepository<RatedRecord, Long> {

    List<RatedRecord> findByCustomerId(Integer customerId);

    List<RatedRecord> findByCustomerIdAndRatingDateBetween(Integer customerId, LocalDateTime startDate, LocalDateTime endDate);

    List<RatedRecord> findByRatingStatus(String ratingStatus);

    @Query("SELECT r FROM RatedRecord r WHERE r.customerId = :customerId AND r.ratingDate BETWEEN :startDate AND :endDate")
    List<RatedRecord> findByCustomerIdAndRatingDateRange(@Param("customerId") Integer customerId, 
                                                        @Param("startDate") LocalDateTime startDate, 
                                                        @Param("endDate") LocalDateTime endDate);

    @Query("SELECT SUM(r.totalCharge) FROM RatedRecord r WHERE r.customerId = :customerId AND r.ratingDate BETWEEN :startDate AND :endDate")
    BigDecimal getTotalChargesForCustomer(@Param("customerId") Integer customerId, 
                                        @Param("startDate") LocalDateTime startDate, 
                                        @Param("endDate") LocalDateTime endDate);

//    @Query("SELECT SUM(r.totalDataUsageGB) FROM RatedRecord r WHERE r.customerId = :customerId AND r.ratingDate BETWEEN :startDate AND :endDate")
//    BigDecimal getTotalDataUsageForCustomer(@Param("customerId") Integer customerId,
//                                          @Param("startDate") LocalDateTime startDate,
//                                          @Param("endDate") LocalDateTime endDate);

    @Query("SELECT r FROM RatedRecord r WHERE r.aaaRecordId = :aaaRecordId")
    RatedRecord findByAaaRecordId(@Param("aaaRecordId") Long aaaRecordId);

    boolean existsByAaaRecordId(Long aaaRecordId);

    java.util.Optional<RatedRecord> findBySessionId(String sessionId);

    @Query("SELECT COUNT(r) FROM RatedRecord r WHERE r.ratingStatus = :status")
    Long countByRatingStatus(@Param("status") String status);

    @Query("SELECT r FROM RatedRecord r WHERE r.ratePackageId = :ratePackageId AND r.ratingDate BETWEEN :startDate AND :endDate")
    List<RatedRecord> findByRatePackageIdAndDateRange(@Param("ratePackageId") Long ratePackageId, 
                                                     @Param("startDate") LocalDateTime startDate, 
                                                     @Param("endDate") LocalDateTime endDate);

    @Query("SELECT r FROM RatedRecord r WHERE r.postpaidPlanId = :postpaidPlanId AND r.ratingDate BETWEEN :startDate AND :endDate")
    List<RatedRecord> findByPostpaidPlanIdAndDateRange(@Param("postpaidPlanId") Integer postpaidPlanId, 
                                                      @Param("startDate") LocalDateTime startDate, 
                                                      @Param("endDate") LocalDateTime endDate);
} 
