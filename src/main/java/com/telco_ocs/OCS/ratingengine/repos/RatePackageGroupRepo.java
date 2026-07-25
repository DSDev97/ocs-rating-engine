package com.telco_ocs.OCS.ratingengine.repos;


import com.telco_ocs.OCS.ratingengine.model.RatePackage;
import com.telco_ocs.OCS.ratingengine.model.RatePackageGroup;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.querydsl.QuerydslPredicateExecutor;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RatePackageGroupRepo extends JpaRepository<RatePackageGroup, Long>, QuerydslPredicateExecutor<RatePackageGroup> {

    @Query("SELECT count(*) FROM RatePackageGroup r WHERE r.groupName = :groupName AND r.isDeleted = false")
    Integer duplicateVerifyAtSave(@Param("groupName") String groupName);

    @Query(value = "SELECT count(*) from RatePackageGroup r WHERE r.groupName = :groupName AND r.isDeleted = false AND r.groupId = :id")
    Integer duplicateVerifyAtEdit(@Param("groupName") String packageName, @Param("id") Long id);

    @Query("SELECT COUNT(r) FROM RatePackageGroup r WHERE r.groupId = :id AND r.isDeleted = false")
    Integer deleteVerify(@Param("id") Long id);

    @Query("SELECT rpg FROM RatePackageGroup rpg WHERE rpg.isDeleted = false")
    Page<RatePackageGroup> findAllByIsDeletedFalse(Pageable pageable);
    @Query("SELECT rpg FROM RatePackageGroup rpg " +
            "WHERE rpg.isDeleted = false AND (" +
            "LOWER(COALESCE(rpg.groupName, '')) LIKE LOWER(CONCAT('%', :searchTerm, '%')) " +
            "OR LOWER(COALESCE(rpg.description, '')) LIKE LOWER(CONCAT('%', :searchTerm, '%'))" +
            ")")
    List<RatePackageGroup> searchRatePackageGroups(
            @Param("searchTerm") String searchTerm);
}
