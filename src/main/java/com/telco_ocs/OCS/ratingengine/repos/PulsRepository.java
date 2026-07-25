package com.telco_ocs.OCS.ratingengine.repos;

import com.telco_ocs.OCS.ratingengine.model.PulseManagement;
import com.telco_ocs.OCS.ratingengine.model.Zone;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PulsRepository  extends JpaRepository<PulseManagement, Long> {
    @Query("SELECT count(*) FROM PulseManagement r WHERE r.pulseName = :pulseName AND r.isDeleted = false")
    Integer duplicateVerifyAtSave(@Param("pulseName") String pulseName);

    @Query(value = "SELECT count(*) from PulseManagement r WHERE r.pulseName = :pulseName AND r.isDeleted = false AND r.id = :id")
    Integer duplicateVerifyAtEdit(@Param("pulseName") String pulseName, @Param("id") Long id);

    @Query("SELECT COUNT(r) FROM PulseManagement r WHERE r.id = :id AND r.isDeleted = false")
    Integer deleteVerify(@Param("id") Long id);

    @Query("SELECT p FROM PulseManagement p WHERE p.isDeleted = false")
    Page<PulseManagement> findAllByIsDeletedFalse(Pageable pageable);
// Add this method to your existing PulseManagementRepository interface

    @Query("SELECT p FROM PulseManagement p WHERE " +
            "(LOWER(p.pulseName) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR " +
            "CAST(p.pulseValue AS string) LIKE CONCAT('%', :searchTerm, '%'))")
    List<PulseManagement> searchByNameOrValue(@Param("searchTerm") String searchTerm);
}
