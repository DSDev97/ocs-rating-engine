package com.telco_ocs.OCS.ratingengine.repos;

import com.telco_ocs.OCS.ratingengine.model.ErrorRateRequest;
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
public interface ErrorRateRequestRepository extends JpaRepository<ErrorRateRequest, Long>, QuerydslPredicateExecutor<ErrorRateRequest> {

    /**
     * Fetch all pending error rate requests (status = 'NEW' and not deleted)
     *
     * @return List of pending error rate requests
     */
    @Query("SELECT e FROM ErrorRateRequest e WHERE e.status = 'NEW' AND e.isDelete = false AND e.isActive = true ORDER BY e.requestedAt ASC")
    List<ErrorRateRequest> fetchPendingErrorRateRequests();

    /**
     * Find all error rate requests with pagination (excluding soft-deleted)
     *
     * @param pageable Pagination parameters
     * @return Page of error rate requests
     */
    @Query("SELECT e FROM ErrorRateRequest e WHERE e.isDelete = false ORDER BY e.createdAt DESC")
    Page<ErrorRateRequest> findAllActive(Pageable pageable);

    /**
     * Find all error rate requests without pagination (excluding soft-deleted)
     *
     * @return List of all active error rate requests
     */
    @Query("SELECT e FROM ErrorRateRequest e WHERE e.isDelete = false ORDER BY e.createdAt DESC")
    List<ErrorRateRequest> findAllActive();

    /**
     * Find error rate request by request ID (excluding soft-deleted)
     *
     * @param requestId The unique request ID
     * @return ErrorRateRequest or empty
     */
    @Query("SELECT e FROM ErrorRateRequest e WHERE e.requestId = :requestId AND e.isDelete = false")
    Optional<ErrorRateRequest> findByRequestId(@Param("requestId") String requestId);

    @Query("SELECT e FROM ErrorRateRequest e WHERE e.requestId = :requestId AND e.status = :status AND e.isDelete = false")
    Optional<ErrorRateRequest> findByRequestIdAndStatus(@Param("requestId") String requestId, @Param("status") String status);

    /**
     * Find by ID (excluding soft-deleted)
     *
     * @param id Primary key
     * @return ErrorRateRequest or empty
     */
    @Query("SELECT e FROM ErrorRateRequest e WHERE e.id = :id AND e.isDelete = false")
    Optional<ErrorRateRequest> findByIdActive(@Param("id") Long id);

    /**
     * Find error rate requests by status
     *
     * @param status The status to filter by
     * @param pageable Pagination parameters
     * @return Page of error rate requests with the given status
     */
    @Query("SELECT e FROM ErrorRateRequest e WHERE e.status = :status AND e.isDelete = false ORDER BY e.createdAt DESC")
    Page<ErrorRateRequest> findByStatus(@Param("status") String status, Pageable pageable);

    /**
     * Count pending requests
     *
     * @return Count of requests with status 'NEW'
     */
    @Query("SELECT COUNT(e) FROM ErrorRateRequest e WHERE e.status = 'NEW' AND e.isDelete = false AND e.isActive = true")
    long countPendingRequests();

    /**
     * Count requests by status
     *
     * @param status The status to count
     * @return Count of requests with given status
     */
    @Query("SELECT COUNT(e) FROM ErrorRateRequest e WHERE e.status = :status AND e.isDelete = false")
    long countByStatus(@Param("status") String status);

    /**
     * Check if request ID exists
     *
     * @param requestId The request ID to check
     * @return true if exists, false otherwise
     */
    @Query("SELECT CASE WHEN COUNT(e) > 0 THEN true ELSE false END FROM ErrorRateRequest e WHERE e.requestId = :requestId AND e.isDelete = false")
    boolean existsByRequestId(@Param("requestId") String requestId);

    @Query("SELECT e FROM ErrorRateRequest e WHERE " +
            "e.status = 'PENDING' AND " +
            "e.enable = true AND " +
            "e.isActive = true " +
            "ORDER BY e.requestedAt ASC")
    List<ErrorRateRequest> findPendingRequests();

    @Query("SELECT COUNT(e) FROM ErrorRateRequest e WHERE e.isActive = true AND e.isDelete = false")
    Integer countActiveRequests();
}
