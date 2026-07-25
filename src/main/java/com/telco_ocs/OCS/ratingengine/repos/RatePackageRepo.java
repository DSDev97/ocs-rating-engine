package com.telco_ocs.OCS.ratingengine.repos;

import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.ratingengine.enums.ServiceType;
import com.telco_ocs.OCS.ratingengine.model.RatePackage;
import com.telco_ocs.OCS.ratingengine.model.Zone;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.querydsl.QuerydslPredicateExecutor;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RatePackageRepo extends JpaRepository<RatePackage, Long>, QuerydslPredicateExecutor<RatePackage> {

    /**
     * Find rate package by ID (not deleted)
     */
    @Query("SELECT rp FROM RatePackage rp WHERE rp.id = :id AND rp.isDeleted = false")
    Optional<RatePackage> findByIdAndNotDeleted(@Param("id") Long id);

    /**
     * Find rate package by name
     */
    Optional<RatePackage> findByPackageNameAndIsDeletedFalse(String packageName);

    /**
     * Find all active rate packages (not deleted)
     */
    @Query("SELECT rp FROM RatePackage rp WHERE rp.isDeleted = false")
    List<RatePackage> findAllActive();

    /**
     * Find rate packages by service type and package type
     * Used during rating to find applicable packages
     */
    @Query("SELECT rp FROM RatePackage rp " +
            "WHERE rp.serviceType = :serviceType " +
            "AND rp.packageType = :packageType " +
            "AND rp.isDeleted = false " +
            "ORDER BY rp.id")
    List<RatePackage> findByServiceTypeAndPackageType(
            @Param("serviceType") ServiceType serviceType,
            @Param("packageType") PackageType packageType
    );

    /**
     * Find rate packages with pulse information eagerly loaded
     * CRITICAL for rating engine performance
     */
    @Query("SELECT rp FROM RatePackage rp " +
            "LEFT JOIN FETCH rp.pulse " +
            "WHERE rp.id = :id AND rp.isDeleted = false")
    Optional<RatePackage> findByIdWithPulse(@Param("id") Long id);

    /**
     * Find rate packages by service type with pulse loaded
     */
    @Query("SELECT rp FROM RatePackage rp " +
            "LEFT JOIN FETCH rp.pulse " +
            "WHERE rp.serviceType = :serviceType " +
            "AND rp.isDeleted = false")
    List<RatePackage> findByServiceTypeWithPulse(@Param("serviceType") ServiceType serviceType);

    /**
     * Find rate packages where pulse is applied
     */
    @Query("SELECT rp FROM RatePackage rp " +
            "WHERE rp.isPulseApplied = true " +
            "AND rp.isDeleted = false")
    List<RatePackage> findAllWithPulseApplied();

    /**
     * Count active rate packages by service type
     */
    @Query("SELECT COUNT(rp) FROM RatePackage rp " +
            "WHERE rp.serviceType = :serviceType " +
            "AND rp.isDeleted = false")
    long countByServiceType(@Param("serviceType") ServiceType serviceType);

    @Query("SELECT count(*) FROM RatePackage r WHERE r.packageName = :packageName AND r.isDeleted = false")
    Integer duplicateVerifyAtSave(@Param("packageName") String packageName);

    @Query(value = "SELECT count(*) from RatePackage r WHERE r.packageName = :packageName AND r.isDeleted = false AND r.id = :id")
    Integer duplicateVerifyAtEdit(@Param("packageName") String packageName, @Param("id") Long id);

    @Query("SELECT COUNT(r) FROM RatePackage r WHERE r.id = :id AND r.isDeleted = false")
    Integer deleteVerify(@Param("id") Long id);

    List<RatePackage> findByServiceType(ServiceType serviceType);

    @Query("SELECT rp FROM RatePackage rp WHERE rp.isDeleted = false")
    Page<RatePackage> findAllByIsDeletedFalse(Pageable pageable);

    @Query("SELECT rp FROM RatePackage rp " +
            "WHERE rp.isDeleted = false AND (" +
            "LOWER(rp.packageName) LIKE LOWER(CONCAT('%', :searchTerm, '%')) " +
            "OR LOWER(CAST(rp.serviceType AS string)) LIKE LOWER(CONCAT('%', :searchTerm, '%')))")
    List<RatePackage> searchRatePackages(@Param("searchTerm") String searchTerm);
}
