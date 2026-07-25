package com.telco_ocs.OCS.ratingengine.repos;

import com.telco_ocs.OCS.ratingengine.model.ReRateRequest;
import feign.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.querydsl.QuerydslPredicateExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReRateRequestRepository extends JpaRepository<ReRateRequest, Long>, QuerydslPredicateExecutor<ReRateRequest> {

    /**
     * Fetch all pending re-rate requests (status = 'NEW' and not deleted)
     *
     * @return List of pending re-rate requests
     */
    @Query("SELECT r FROM ReRateRequest r WHERE r.status = 'NEW' AND r.isDelete = false AND r.isActive = true ORDER BY r.requestedAt ASC")
    List<ReRateRequest> fetchPendingReRateRequests();

    /**
     * Find all re-rate requests with pagination (excluding soft-deleted)
     *
     * @param pageable Pagination parameters
     * @return Page of re-rate requests
     */
    @Query("SELECT r FROM ReRateRequest r WHERE r.isDelete = false ORDER BY r.createdAt DESC")
    Page<ReRateRequest> findAllActive(Pageable pageable);

    /**
     * Find all re-rate requests without pagination (excluding soft-deleted)
     *
     * @return List of all active re-rate requests
     */
    @Query("SELECT r FROM ReRateRequest r WHERE r.isDelete = false ORDER BY r.createdAt DESC")
    List<ReRateRequest> findAllActive();

    /**
     * Find re-rate request by request ID (excluding soft-deleted)
     *
     * @param requestId The unique request ID
     * @return ReRateRequest or empty
     */
    @Query("SELECT r FROM ReRateRequest r WHERE r.requestId = :requestId AND r.isDelete = false")
    Optional<ReRateRequest> findByRequestId(@Param("requestId") String requestId);

    @Query("SELECT r FROM ReRateRequest r WHERE r.requestId = :requestId AND r.status = :status AND r.isDelete = false")
    Optional<ReRateRequest> findByRequestIdAndStatus(@Param("requestId") String requestId, @Param("status") String status);

    /**
     * Find by ID (excluding soft-deleted)
     *
     * @param id Primary key
     * @return ReRateRequest or empty
     */
    @Query("SELECT r FROM ReRateRequest r WHERE r.id = :id AND r.isDelete = false")
    Optional<ReRateRequest> findByIdActive(@Param("id") Long id);

    /**
     * Find re-rate requests by status
     *
     * @param status The status to filter by
     * @param pageable Pagination parameters
     * @return Page of re-rate requests with the given status
     */
    @Query("SELECT r FROM ReRateRequest r WHERE r.status = :status AND r.isDelete = false ORDER BY r.createdAt DESC")
    Page<ReRateRequest> findByStatus(@Param("status") String status, Pageable pageable);

    /**
     * Count pending requests
     *
     * @return Count of requests with status 'NEW'
     */
    @Query("SELECT COUNT(r) FROM ReRateRequest r WHERE r.status = 'NEW' AND r.isDelete = false AND r.isActive = true")
    long countPendingRequests();

    /**
     * Count requests by status
     *
     * @param status The status to count
     * @return Count of requests with given status
     */
    @Query("SELECT COUNT(r) FROM ReRateRequest r WHERE r.status = :status AND r.isDelete = false")
    long countByStatus(@Param("status") String status);

    /**
     * Check if request ID exists
     *
     * @param requestId The request ID to check
     * @return true if exists, false otherwise
     */
    @Query("SELECT CASE WHEN COUNT(r) > 0 THEN true ELSE false END FROM ReRateRequest r WHERE r.requestId = :requestId AND r.isDelete = false")
    boolean existsByRequestId(@Param("requestId") String requestId);

    @Query("SELECT r FROM ReRateRequest r WHERE " +
            "r.status = 'PENDING' AND " +
            "r.enable = true AND " +
            "r.isActive = true " +
            "ORDER BY r.requestedAt ASC")
    List<ReRateRequest> findPendingRequests();

    @Query("SELECT COUNT(r) FROM RatedRecord r WHERE r.username = :userName")
    Integer fetchPendingRequestCount(@Param("userName") String userName);
}
