package com.telco_ocs.OCS.ratingengine.repos;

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
public interface ZoneRepository extends JpaRepository<Zone, Long>, QuerydslPredicateExecutor<Zone> {

    /**
     * Find zone mapping by zone name
     */
    Optional<Zone> findByZoneName(String zoneName);

    /**
     * Find all zone mappings by zone name (case-insensitive)
     */
    @Query("SELECT z FROM Zone z WHERE LOWER(z.zoneName) = LOWER(:zoneName)")
    List<Zone> findByZoneNameIgnoreCase(@Param("zoneName") String zoneName);

    /**
     * Find zone mapping by exact prefix pattern
     */
    Optional<Zone> findByPrefixPattern(String prefixPattern);

    /**
     * Find zone mappings where called number matches prefix pattern
     * CRITICAL for zone lookup during CCR-Initial
     *
     * Note: This uses SQL LIKE for pattern matching
     * For better performance, use Trie data structure (as provided earlier)
     */
    @Query("SELECT z FROM Zone z " +
            "WHERE :calledNumber LIKE CONCAT(REPLACE(z.prefixPattern, '%', ''), '%')")
    List<Zone> findMatchingZones(@Param("calledNumber") String calledNumber);

    /**
     * Find zone mapping that matches called number prefix
     * Returns first match (use with caution - prefer Trie for production)
     */
    @Query(value = "SELECT * FROM tblm_zone z " +
            "WHERE :calledNumber LIKE CONCAT(REPLACE(z.prefix_pattern, '%', ''), '%') " +
            "ORDER BY LENGTH(REPLACE(z.prefix_pattern, '%', '')) DESC " +
            "LIMIT 1",
            nativeQuery = true)
    Optional<Zone> findBestMatchingZone(@Param("calledNumber") String calledNumber);

    /**
     * Find all zone mappings with prefix starting with specific digits
     * Useful for building Trie cache
     */
    @Query("SELECT z FROM Zone z " +
            "WHERE z.prefixPattern LIKE CONCAT(:prefix, '%')")
    List<Zone> findByPrefixStartingWith(@Param("prefix") String prefix);

    /**
     * Get all unique zone names
     */
    @Query("SELECT DISTINCT z.zoneName FROM Zone z ORDER BY z.zoneName")
    List<String> findAllUniqueZoneNames();

    /**
     * Count zone mappings per zone name
     */
    @Query("SELECT z.zoneName, COUNT(z) FROM Zone z " +
            "GROUP BY z.zoneName")
    List<Object[]> countMappingsPerZone();

    /**
     * Find zone mappings for Trie initialization
     * Returns all mappings ordered by prefix length (longer first)
     */
    @Query("SELECT z FROM Zone z " +
            "ORDER BY LENGTH(REPLACE(z.prefixPattern, '%', '')) DESC")
    List<Zone> findAllOrderedByPrefixLength();

    @Query("SELECT z FROM Zone z WHERE z.isDeleted = false")
    List<Zone> findAllActive();
    @Query("SELECT z FROM Zone z WHERE z.isDeleted = false")
    Page<Zone> findAllByIsDeletedFalse(Pageable pageable);

    @Query("SELECT z FROM Zone z " +
            "WHERE z.isDeleted = false AND (" +
            "LOWER(z.zoneName) LIKE LOWER(CONCAT('%', :searchTerm, '%')) " +
            "OR z.prefixPattern LIKE CONCAT('%', :searchTerm, '%'))")
    List<Zone> searchZones(@Param("searchTerm") String searchTerm);
}
