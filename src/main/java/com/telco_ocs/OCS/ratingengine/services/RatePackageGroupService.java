package com.telco_ocs.OCS.ratingengine.services;

import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.enums.ServiceType;
import com.telco_ocs.OCS.ratingengine.config.RemoveFromRegistry;
import com.telco_ocs.OCS.ratingengine.dto.RatePackageGroupDTO;
import com.telco_ocs.OCS.ratingengine.dto.RatePackageGroupMappingDTO;
import com.telco_ocs.OCS.ratingengine.model.RatePackage;
import com.telco_ocs.OCS.ratingengine.model.RatePackageGroup;
import com.telco_ocs.OCS.ratingengine.model.RatePackageGroupMapping;
import com.telco_ocs.OCS.ratingengine.model.Zone;
import com.telco_ocs.OCS.ratingengine.registry.RatePackageGroupMappingRegistry;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageGroupMappingRepo;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageGroupRepo;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageRepo;
import com.telco_ocs.OCS.ratingengine.repos.ZoneRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import javax.persistence.EntityNotFoundException;
import javax.transaction.Transactional;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service("ratingEngineRatePackageGroupService")
@Slf4j
public class RatePackageGroupService {

    @Autowired
    private RatePackageGroupRepo packageGroupRepo;

    @Autowired
    private RatePackageRepo ratePackageRepo;

    @Autowired
    private RatePackageGroupMappingRepo mappingRepo;

    @Autowired
    private RatePackageGroupMappingRegistry mappingRegistry;

    @Autowired
    private ZoneLookupService zoneLookupService;

    @Autowired
    private ZoneRepository zoneRepository;

    @Transactional
    public void saveRatePackageMapping(RatePackageGroupDTO dto) {
        log.info("Creating new rate package group: {}", dto.getGroupName());

        try {
            // Validate
            validateRatePackageGroupDTO(dto);

            // Check if group already exists
            if (packageGroupRepo.existsById(dto.getGroupId())) {
                throw new IllegalArgumentException("Rate package group with ID " + dto.getGroupId() + " already exists");
            }

            // Create RatePackageGroup entity
            RatePackageGroup packageGroup = new RatePackageGroup();
            packageGroup.setGroupId(dto.getGroupId());
            packageGroup.setGroupName(dto.getGroupName());
            packageGroup.setDescription(dto.getDescription());
            packageGroup.setCreatedDate(LocalDateTime.now());
            packageGroup.setModifiedDate(LocalDateTime.now());
            packageGroup.setIsDeleted(false);

            // Save group first
            RatePackageGroup savedGroup = packageGroupRepo.save(packageGroup);
            log.info("Rate package group saved: ID={}", savedGroup.getGroupId());

            // Create and save mappings
            if (dto.getRatePackageGroupMappingDTOS() != null && !dto.getRatePackageGroupMappingDTOS().isEmpty()) {
                List<RatePackageGroupMapping> mappings = createMappingsFromDTO(dto);
                List<RatePackageGroupMapping> savedMappings = mappingRepo.saveAll(mappings);

                // Add to registry
                mappingRegistry.addMappingToRegistry(savedMappings);
                zoneLookupService.invalidateZoneCache(dto.getGroupId());
                log.info("Created {} mappings for group ID={}", savedMappings.size(), savedGroup.getGroupId());
            }
        } catch (Exception e) {
            log.error("Error creating rate package group", e);
            throw new RuntimeException("Failed to create rate package group: " + e.getMessage(), e);
        }
    }

    private RatePackageGroup dtoToEntity(RatePackageGroup packageGroup, RatePackageGroupDTO ratePackageGroup) {
        if (packageGroup == null) {
            packageGroup = new RatePackageGroup();
            packageGroup.setGroupId(ratePackageGroup.getGroupId());
            packageGroup.setGroupName(ratePackageGroup.getGroupName());
            packageGroup.setDescription(ratePackageGroup.getDescription());
            // packageGroup.setEffectiveDate(ratePackageGroup.getEffectiveDate());
            //        packageGroup.setExpiryDate(ratePackageGroup.getExpiryDate());
            packageGroup.setCreatedDate(ratePackageGroup.getCreatedDate());
            packageGroup.setModifiedDate(ratePackageGroup.getModifiedDate());
            packageGroupRepo.save(packageGroup);
        } else {
            packageGroup.setGroupId(ratePackageGroup.getGroupId());
            packageGroup.setGroupName(ratePackageGroup.getGroupName());
            packageGroup.setDescription(ratePackageGroup.getDescription());
            // packageGroup.setEffectiveDate(ratePackageGroup.getEffectiveDate());
            //        packageGroup.setExpiryDate(ratePackageGroup.getExpiryDate());
            packageGroup.setCreatedDate(ratePackageGroup.getCreatedDate());
            packageGroup.setModifiedDate(ratePackageGroup.getModifiedDate());
            packageGroupRepo.save(packageGroup);
        }
        List<RatePackageGroupMappingDTO> ratePackageGroupMappingDTOS = ratePackageGroup.getRatePackageGroupMappingDTOS();
        ArrayList<RatePackageGroupMapping> mappings = new ArrayList<>();
        for (RatePackageGroupMappingDTO ratePackageGroupMappingDTO : ratePackageGroupMappingDTOS) {
            RatePackageGroupMapping groupMapping = getRatePackageGroupMapping(ratePackageGroupMappingDTO);
            mappings.add(groupMapping);
        }
        mappingRepo.saveAll(mappings);
        List<RatePackageGroupMapping> ratePackageGroupMappings = mappingRepo.saveAll(mappings);
        mappingRegistry.addMappingToRegistry(ratePackageGroupMappings);
        return packageGroup;
    }

    private static RatePackageGroupMapping getRatePackageGroupMapping(RatePackageGroupMappingDTO ratePackageGroupMappingDTO) {
        RatePackageGroupMapping groupMapping = new RatePackageGroupMapping();
        groupMapping.setId(ratePackageGroupMappingDTO.getId());
        groupMapping.setGroupId(ratePackageGroupMappingDTO.getGroupId());
        groupMapping.setRatePackageId(ratePackageGroupMappingDTO.getRatePackageId());
        groupMapping.setZoneMappingId(ratePackageGroupMappingDTO.getZoneMappingId());
        groupMapping.setCheckedItem(ratePackageGroupMappingDTO.getCheckedItem());
        groupMapping.setEffectiveDate(ratePackageGroupMappingDTO.getEffectiveDate());
        groupMapping.setExpiryDate(ratePackageGroupMappingDTO.getExpiryDate());
        
        // New fields for package type and pulse configuration
        groupMapping.setPackageType(ratePackageGroupMappingDTO.getPackageType());
        groupMapping.setPulseValue(ratePackageGroupMappingDTO.getPulseValue());
        groupMapping.setPulseUnit(ratePackageGroupMappingDTO.getPulseUnit());
        groupMapping.setRoundingMode(ratePackageGroupMappingDTO.getRoundingMode());
        
        return groupMapping;
    }

    @Transactional
    public void updateRatePackageMapping(RatePackageGroupDTO dto) {
        log.info("Updating rate package group: ID={}", dto.getGroupId());

        try {
            // Validate
            validateRatePackageGroupDTO(dto);

            // Check if group exists
            RatePackageGroup existingGroup = packageGroupRepo.findById(dto.getGroupId())
                    .orElseThrow(() -> new EntityNotFoundException("Rate package group not found: " + dto.getGroupId()));

            if (existingGroup.getIsDeleted()) {
                throw new IllegalStateException("Cannot update deleted rate package group: " + dto.getGroupId());
            }

            // Update group fields
            existingGroup.setGroupName(dto.getGroupName());
            existingGroup.setDescription(dto.getDescription());
            existingGroup.setModifiedDate(LocalDateTime.now());

            // Save updated group
            packageGroupRepo.save(existingGroup);

            // Delete existing mappings
            List<RatePackageGroupMapping> oldMappings = mappingRepo.findByGroupId(dto.getGroupId());
            if (!oldMappings.isEmpty()) {
                mappingRepo.deleteAllByGroupId(dto.getGroupId());
                log.info("Deleted {} old mappings for group ID={}", oldMappings.size(), dto.getGroupId());
            }

            // Create new mappings
            if (dto.getRatePackageGroupMappingDTOS() != null && !dto.getRatePackageGroupMappingDTOS().isEmpty()) {
                List<RatePackageGroupMapping> newMappings = createMappingsFromDTO(dto);
                List<RatePackageGroupMapping> savedMappings = mappingRepo.saveAll(newMappings);

                // Update registry
                mappingRegistry.addMappingToRegistry(savedMappings);
                zoneLookupService.invalidateZoneCache(dto.getGroupId());
                log.info("Updated {} new mappings for group ID={}", savedMappings.size(), dto.getGroupId());
            }

        } catch (Exception e) {
            log.error("Error updating rate package group", e);
            throw new RuntimeException("Failed to update rate package group: " + e.getMessage(), e);
        }
    }

    @Transactional
    @RemoveFromRegistry(RatePackageGroupMappingRegistry.class)
    public void deleteRatePackageMapping(RatePackageGroupDTO dto) {
        try {
            Long groupId = dto.getGroupId();
            log.info("Deleting rate package group: ID={}", groupId);
            // Check if group exists
            RatePackageGroup group = packageGroupRepo.findById(groupId)
                    .orElseThrow(() -> new EntityNotFoundException("Rate package group not found: " + groupId));

            // Delete mappings
            mappingRepo.deleteMappingsByGroupId(groupId);
            log.info("Deleted all mappings for group ID={}", groupId);

            // Soft delete group
            group.setIsDeleted(true);
            group.setModifiedDate(LocalDateTime.now());
            packageGroupRepo.save(group);
            zoneLookupService.invalidateZoneCache(dto.getGroupId());
            log.info("Rate package group soft deleted: ID={}", groupId);

        } catch (Exception e) {
            log.error("Error deleting rate package group", e);
            throw new RuntimeException("Failed to delete rate package group: " + e.getMessage(), e);
        }
    }

    /**
     * Get RatePackageGroup by ID with mappings
     */
    public RatePackageGroupDTO getRatePackageGroup(Long groupId) {
        log.info("Fetching rate package group: ID={}", groupId);

        RatePackageGroup group = packageGroupRepo.findById(groupId)
                .orElseThrow(() -> new EntityNotFoundException("Rate package group not found: " + groupId));

        if (group.getIsDeleted()) {
            throw new EntityNotFoundException("Rate package group is deleted: " + groupId);
        }

        // Get mappings
        List<RatePackageGroupMapping> mappings = mappingRepo.findActiveByGroupId(groupId, LocalDateTime.now());

        return entityToDTO(group, mappings);
    }

    // ==================== ZONE-BASED RATE PACKAGE SELECTION ====================

    /**
     * Find applicable rate package based on zone, service type, and balance type
     * This is the CRITICAL method for CCR-Initial processing
     *
     * @param groupId Rate package group ID
     * @param phoneNumber Called phone number (for zone lookup)
     * @param serviceType VOICE, DATA, SMS, etc.
     * @param packageType MONETARY or NON_MONETARY
     * @return Applicable RatePackage or null
     */
    public RatePackage findApplicableRatePackage(Long groupId, String phoneNumber,
                                                 ServiceType serviceType, PackageType packageType) {
        log.info("Finding applicable rate package: group={}, phone={}, service={}, packageType={}",
                groupId, truncateNumber(phoneNumber), serviceType, packageType);

        try {
            // Step 1: Lookup zone using Trie (ultra-fast)
            String zoneName = zoneLookupService.getZoneForNumber(groupId, phoneNumber);
            if (zoneName == null) {
                log.warn("No zone found for phone number: {}", truncateNumber(phoneNumber));
                return null;
            }

            log.info("Zone determined: {} for phone: {}", zoneName, truncateNumber(phoneNumber));

            // Step 2: Get zone mapping ID
            Optional<Zone> zoneMapping = zoneRepository.findByZoneName(zoneName);
            if (!zoneMapping.isPresent()) {
                log.warn("Zone mapping not found for zone: {}", zoneName);
                return null;
            }

            Long zoneMappingId = zoneMapping.get().getZoneId();

            // Step 3: Find active mappings for this group
            List<RatePackageGroupMapping> activeMappings = mappingRepo.findActiveByGroupId(
                    groupId, LocalDateTime.now());

            if (activeMappings.isEmpty()) {
                log.warn("No active mappings found for group: {}", groupId);
                return null;
            }

            // Step 4: Filter by zone and service type (checkedItem)
            List<RatePackageGroupMapping> matchingMappings = activeMappings.stream()
                    .filter(m -> m.getZoneMappingId().equals(zoneMappingId))
                    .filter(m -> m.getCheckedItem().equalsIgnoreCase(serviceType.name()))
                    .collect(Collectors.toList());

            if (matchingMappings.isEmpty()) {
                log.warn("No mappings found for zone={}, serviceType={}", zoneName, serviceType);
                return null;
            }

            // Step 5: Find rate packages matching the criteria
            for (RatePackageGroupMapping mapping : matchingMappings) {
                Optional<RatePackage> ratePackageOpt = ratePackageRepo.findById(mapping.getRatePackageId());

                if (ratePackageOpt.isPresent()) {
                    RatePackage ratePackage = ratePackageOpt.get();

                    // Check if package matches service type and package type
                    if (ratePackage.getServiceType().getDescription().equalsIgnoreCase(serviceType.name()) &&
                            ratePackage.getPackageType() == packageType &&
                            !ratePackage.getIsDeleted()) {

                        log.info("Found applicable rate package: ID={}, name={}, zone={}",
                                ratePackage.getId(), ratePackage.getPackageName(), zoneName);
                        return ratePackage;
                    }
                }
            }

            log.warn("No applicable rate package found matching all criteria");
            return null;

        } catch (Exception e) {
            log.error("Error finding applicable rate package", e);
            return null;
        }
    }

    /**
     * Get all rate packages for a zone and service type
     * Useful for analytics and reporting
     */
    public List<RatePackage> getRatePackagesByZone(Long groupId, String zoneName, ServiceType serviceType) {
        log.info("Getting rate packages for group={}, zone={}, service={}", groupId, zoneName, serviceType);

        // Get zone mapping
        Optional<Zone> zoneMapping = zoneRepository.findByZoneName(zoneName);
        if (!zoneMapping.isPresent()) {
            return new ArrayList<>();
        }

        Long zoneMappingId = zoneMapping.get().getZoneId();

        // Get active mappings
        List<RatePackageGroupMapping> activeMappings = mappingRepo.findActiveByGroupId(
                groupId, LocalDateTime.now());

        // Filter and collect rate packages
        return activeMappings.stream()
                .filter(m -> m.getZoneMappingId().equals(zoneMappingId))
                .filter(m -> m.getCheckedItem().equalsIgnoreCase(serviceType.name()))
                .map(m -> ratePackageRepo.findById(m.getRatePackageId()))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .filter(rp -> !rp.getIsDeleted())
                .collect(Collectors.toList());
    }

    // ==================== HELPER METHODS ====================

    /**
     * Create mapping entities from DTO
     */
    private List<RatePackageGroupMapping> createMappingsFromDTO(RatePackageGroupDTO dto) {
        List<RatePackageGroupMapping> mappings = new ArrayList<>();

        for (RatePackageGroupMappingDTO mappingDTO : dto.getRatePackageGroupMappingDTOS()) {
            // Validate mapping
            validateMappingDTO(mappingDTO);

            RatePackageGroupMapping mapping = new RatePackageGroupMapping();
            mapping.setId(mappingDTO.getId());
            mapping.setGroupId(dto.getGroupId());
            mapping.setRatePackageId(mappingDTO.getRatePackageId());
            mapping.setZoneMappingId(mappingDTO.getZoneMappingId());
            mapping.setCheckedItem(mappingDTO.getCheckedItem());
            mapping.setEffectiveDate(mappingDTO.getEffectiveDate() != null ?
                    mappingDTO.getEffectiveDate() : LocalDateTime.now());
            mapping.setExpiryDate(mappingDTO.getExpiryDate());
            
            // New fields for package type and pulse configuration
            mapping.setPackageType(mappingDTO.getPackageType());
            mapping.setPulseValue(mappingDTO.getPulseValue());
            mapping.setPulseUnit(mappingDTO.getPulseUnit());
            mapping.setRoundingMode(mappingDTO.getRoundingMode());

            mappings.add(mapping);
        }

        return mappings;
    }

    /**
     * Convert entity to DTO
     */
    private RatePackageGroupDTO entityToDTO(RatePackageGroup group, List<RatePackageGroupMapping> mappings) {
        RatePackageGroupDTO dto = new RatePackageGroupDTO();
        dto.setGroupId(group.getGroupId());
        dto.setGroupName(group.getGroupName());
        dto.setDescription(group.getDescription());
        dto.setCreatedDate(group.getCreatedDate());
        dto.setModifiedDate(group.getModifiedDate());

        // Convert mappings
        List<RatePackageGroupMappingDTO> mappingDTOs = mappings.stream()
                .map(this::mappingEntityToDTO)
                .collect(Collectors.toList());

        dto.setRatePackageGroupMappingDTOS(mappingDTOs);

        return dto;
    }

    /**
     * Convert mapping entity to DTO
     */
    private RatePackageGroupMappingDTO mappingEntityToDTO(RatePackageGroupMapping mapping) {
        RatePackageGroupMappingDTO dto = new RatePackageGroupMappingDTO();
        dto.setId(mapping.getId());
        dto.setGroupId(mapping.getGroupId());
        dto.setRatePackageId(mapping.getRatePackageId());
        dto.setZoneMappingId(mapping.getZoneMappingId());
        dto.setCheckedItem(mapping.getCheckedItem());
        dto.setEffectiveDate(mapping.getEffectiveDate());
        dto.setExpiryDate(mapping.getExpiryDate());
        
        // New fields for package type and pulse configuration
        dto.setPackageType(mapping.getPackageType());
        dto.setPulseValue(mapping.getPulseValue());
        dto.setPulseUnit(mapping.getPulseUnit());
        dto.setRoundingMode(mapping.getRoundingMode());
        
        return dto;
    }

    // ==================== VALIDATION ====================

    /**
     * Validate RatePackageGroupDTO
     */
    private void validateRatePackageGroupDTO(RatePackageGroupDTO dto) {
        if (dto.getGroupId() == null) {
            throw new IllegalArgumentException("Group ID is required");
        }
        if (dto.getGroupName() == null || dto.getGroupName().trim().isEmpty()) {
            throw new IllegalArgumentException("Group name is required");
        }
    }

    /**
     * Validate mapping DTO
     */
    private void validateMappingDTO(RatePackageGroupMappingDTO dto) {
        if (dto.getZoneMappingId() == null) {
            throw new IllegalArgumentException("Zone mapping ID is required in mapping");
        }
//        if (dto.getCheckedItem() == null || dto.getCheckedItem().trim().isEmpty()) {
//            throw new IllegalArgumentException("Checked item (service type) is required in mapping");
//        }
        if (dto.getPackageType() == null) {
            throw new IllegalArgumentException("Package type is required in mapping");
        }

        // Validate based on package type
        if (dto.getPackageType() == PackageType.NON_MONETARY) {
            // NON_MONETARY: pulse config required, rate package should be null
            if (dto.getPulseValue() == null || dto.getPulseUnit() == null || dto.getRoundingMode() == null) {
                throw new IllegalArgumentException("Pulse configuration (pulseValue, pulseUnit, roundingMode) is required for NON_MONETARY mapping");
            }
            if (dto.getRatePackageId() != null) {
                throw new IllegalArgumentException("Rate package ID should be null for NON_MONETARY mapping");
            }
        } else if (dto.getPackageType() == PackageType.MONETARY) {
            // MONETARY: rate package required, pulse config should be null
            if (dto.getRatePackageId() == null) {
                throw new IllegalArgumentException("Rate package ID is required for MONETARY mapping");
            }
            if (dto.getPulseValue() != null || dto.getPulseUnit() != null || dto.getRoundingMode() != null) {
                throw new IllegalArgumentException("Pulse configuration should be null for MONETARY mapping");
            }
            // Verify rate package exists
            if (!ratePackageRepo.existsById(dto.getRatePackageId())) {
                throw new IllegalArgumentException("Rate package not found: " + dto.getRatePackageId());
            }
        }

        // Verify zone mapping exists
        if (!zoneRepository.existsById(dto.getZoneMappingId())) {
            throw new IllegalArgumentException("Zone mapping not found: " + dto.getZoneMappingId());
        }
    }

    /**
     * Truncate phone number for logging (privacy)
     */
    private String truncateNumber(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.length() <= 6) {
            return phoneNumber;
        }
        return phoneNumber.substring(0, 6) + "***";
    }

}
