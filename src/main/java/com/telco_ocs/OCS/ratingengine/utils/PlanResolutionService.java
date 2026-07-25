package com.telco_ocs.OCS.ratingengine.utils;

import com.telco_ocs.OCS.entity.CustPlanMappping;
import com.telco_ocs.OCS.entity.PostpaidPlan;
import com.telco_ocs.OCS.enums.PackageType;
import com.telco_ocs.OCS.enums.ServiceType;
import com.telco_ocs.OCS.ratingengine.model.RatePackage;
import com.telco_ocs.OCS.ratingengine.model.RatePackageGroupMapping;
import com.telco_ocs.OCS.ratingengine.model.Zone;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageGroupMappingRepo;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageRepo;
import com.telco_ocs.OCS.ratingengine.repos.ZoneRepository;
import com.telco_ocs.OCS.ratingengine.services.ZoneLookupService;
import com.telco_ocs.OCS.repository.CustPlanMappingRepository;
import com.telco_ocs.OCS.repository.PostpaidPlanRepository;
import com.telco_ocs.OCS.sessionManager.services.CacheService;
import com.telecom.ocs.grpc.CCRInitialRequest;
import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * PlanResolutionService handles plan resolution for customers with multiple plans.
 * Features:
 * - Supports multiple plans per customer with priority-based selection
 * - Sorts plans by priority (highest = 100, decremented accordingly)
 * - Filters plans by voiceFlag attribute
 * - Returns first matching plan with voice service enabled
 * - Falls back to lower priority plans if higher priority plans don't have voice enabled
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PlanResolutionService {

    private final CustPlanMappingRepository custPlanMappingRepository;
    private final PostpaidPlanRepository postpaidPlanRepository;
    private final RatePackageRepo ratePackageRepo;
    private final ZoneRepository zoneRepository;
    private final RatePackageGroupMappingRepo ratePackageGroupMappingRepo;
    private final ZoneLookupService zoneLookupService;
    private final CacheService cacheService;

    /**
     * Resolve plan for subscriber with priority-based sorting and voice plan filtering.
     * Algorithm:
     * 1. Fetch all plan mappings for customer
     * 2. Sort by priority (descending: 100 -> 99 -> 98...)
     * 3. For each mapping in priority order:
     *    - Fetch the plan
     *    - Check if voiceFlag is enabled
     *    - Return first matching plan
     * 4. If no voice plan found, throw exception
     * 
     * @param serviceType Service type (VOICE, SMS, DATA)
     * @return PlanResolutionResult with plan and metadata
     * @throws IllegalArgumentException if no valid voice plan found
     */

    public PlanResolutionResult resolvePlan(String customerId, CCRInitialRequest request, ServiceType serviceType) {
        String subscriberId = customerId;
        String callingNumber = request.getCalledNumber();
        try {
            log.debug("[PLAN-RESOLVE] Starting plan resolution: subscriber={}, serviceType={}",
                    subscriberId, serviceType);

            // Step 1: Fetch all plan mappings for customer
            Integer custId = Integer.parseInt(subscriberId);
            List<CustPlanMappping> custPlanMappingList = custPlanMappingRepository.findByCustid(custId);

            if (custPlanMappingList == null || custPlanMappingList.isEmpty()) {
                log.error("[PLAN-RESOLVE] No plan mappings found for subscriber: {}", subscriberId);
                throw new IllegalArgumentException("No plan mapping found for subscriber: " + subscriberId);
                }

            log.debug("[PLAN-RESOLVE] Found {} plan mappings for subscriber: {}",
                    custPlanMappingList.size(), subscriberId);

            // Step 2: Sort by priority (descending: highest priority first)
            // Priority: 100 (highest) -> 99 -> 98 -> ... (lowest)
            List<CustPlanMappping> sortedMappings = sortByPriority(custPlanMappingList);

            log.debug("[PLAN-RESOLVE] Sorted mappings by priority for subscriber: {}", subscriberId);
            sortedMappings.forEach(m -> log.debug("[PLAN-RESOLVE] Priority: {}, PlanId: {}",
                    m.getPriority(), m.getPlanId()));

            // Step 3: Iterate through sorted mappings and find first plan with voice enabled
            for (CustPlanMappping custPlanMapping : sortedMappings) {
                PostpaidPlan plan = postpaidPlanRepository.findById(custPlanMapping.getPlanId())
                        .orElse(null);

                if (plan == null) {
                    log.warn("[PLAN-RESOLVE] Plan not found for planId: {}, skipping",
                            custPlanMapping.getPlanId());
                    continue;
                }

                // Check if voice service is enabled for this plan
                if (isVoicePlanEnabled(plan)) {
                    log.info("[PLAN-RESOLVE] Resolved plan: subscriber={}, planId={}, priority={}, voiceFlag={}",
                            subscriberId, plan.getId(), custPlanMapping.getPriority(), plan.getVoiceFlag());

                    // Resolve rate package for the calling number
                    RatePackageResolutionResult result = resolveRatePackage(plan.getVoiceRatePackageGroup(), callingNumber);
                    if (result == null) {
                        log.error("[PLAN-RESOLVE] Failed to resolve rate package: subscriber={}, packageGroupId={}",
                                subscriberId, plan.getVoiceRatePackageGroup());
                        continue;
                    }

                    RatePackageGroupMapping monetaryRatePackageGroupMapping = result.getMonetaryMapping();
                    RatePackageGroupMapping nonMonetaryRatePackageGroupMapping = result.getNonMonetaryMapping();
                    String zone = result.getZone();

                    // Load MONETARY rate package
                    RatePackage monetaryRatePackage = ratePackageRepo.findById(monetaryRatePackageGroupMapping.getRatePackageId()).orElse(null);
                    if (monetaryRatePackage == null) {
                        log.error("[PLAN-RESOLVE] MONETARY rate package not found: {}", monetaryRatePackageGroupMapping.getRatePackageId());
                        continue;
                    }
                    log.debug("[PLAN-RESOLVE] Resolved rate package: zone={}, ratePackageId={}", zone, monetaryRatePackage.getId());
                    cacheService.putRatePackage(monetaryRatePackage.getId(), monetaryRatePackage);

                    return PlanResolutionResult.builder()
                            .plan(plan)
                            .packageGroupId(plan.getVoiceRatePackageGroup())
                            .custPlanMapping(custPlanMapping)
                            .nonMonetaryRatePackageGroupMapping(nonMonetaryRatePackageGroupMapping)
                            .monetaryRatePackageGroupMapping(monetaryRatePackageGroupMapping)
                            .ratePackage(monetaryRatePackage)
                            .zone(zone)
                            .build();
                } else {
                    log.debug("[PLAN-RESOLVE] Voice not enabled for planId: {}, priority: {}, trying next",
                            plan.getId(), custPlanMapping.getPriority());
                }
            }

            // Step 4: No voice plan found in any priority level
            log.error("[PLAN-RESOLVE] No voice plan found for subscriber: {}", subscriberId);
            throw new IllegalArgumentException(
                    "No voice plan found for subscriber: " + subscriberId +
                    ". All plans either don't exist or have voice disabled.");

        } catch (NumberFormatException e) {
            log.error("[PLAN-RESOLVE] Invalid subscriber ID format: {}", subscriberId, e);
            throw new IllegalArgumentException("Invalid subscriber ID format: " + subscriberId, e);
        } catch (Exception e) {
            log.error("[PLAN-RESOLVE] Error resolving plan for subscriber: {}", subscriberId, e);
            throw e;
        }
    }

    /**
     * Sort plan mappings by priority in descending order (highest priority first).
     * Priority values: 100 (highest) -> 99 -> 98 -> ... (lowest)
     * Uses Comparator for efficient sorting.
     * 
     * @param mappings List of plan mappings to sort
     * @return Sorted list by priority (descending)
     */
    private List<CustPlanMappping> sortByPriority(List<CustPlanMappping> mappings) {
        return mappings.stream()
                .sorted(
                    Comparator.comparing(CustPlanMappping::getPriority, Comparator.nullsLast(Comparator.reverseOrder()))
                ).collect(Collectors.toList());
    }

    /**
     * Check if voice service is enabled for the plan.
     * Conditions for voice plan:
     * - voiceFlag must be true (not null and not false)
     * - voiceQuota must be present (> 0)
     * - voiceUnit must be specified
     * - voiceRatePackageGroup must be configured
     * 
     * @param plan PostpaidPlan to check
     * @return true if voice service is enabled, false otherwise
     */
    private boolean isVoicePlanEnabled(PostpaidPlan plan) {
        if (plan == null) {
            return false;
        }

        boolean voiceFlagEnabled = plan.getVoiceFlag() != null && plan.getVoiceFlag();
        boolean voiceQuotaPresent = plan.getVoiceLimit() != null && plan.getVoiceLimit() > 0;
        boolean voiceUnitSpecified = plan.getVoicetype() != null && !plan.getVoicetype().isEmpty();
        boolean voiceRatePackageConfigured = plan.getVoiceRatePackageGroup() != null && plan.getVoiceRatePackageGroup() > 0;

        boolean isEnabled = voiceFlagEnabled && voiceQuotaPresent && voiceUnitSpecified && voiceRatePackageConfigured;

        log.debug("[PLAN-VOICE-CHECK] PlanId: {}, voiceFlag: {}, voiceQuota: {}, voiceUnit: {}, voiceRatePackageGroup: {}, isEnabled: {}",
                plan.getId(), voiceFlagEnabled, voiceQuotaPresent, voiceUnitSpecified, voiceRatePackageConfigured, isEnabled);

        return isEnabled;
    }

    private boolean isSmsPlanEnabled(PostpaidPlan plan) {
        if (plan == null) {
            return false;
        }

        boolean smsFlagEnabled = plan.getSmsFlag() != null && plan.getSmsFlag();
        boolean smsQuotaPresent = plan.getSmsLimit() != null && plan.getSmsLimit() > 0;
        boolean smsUnitSpecified = plan.getSmstype() != null && !plan.getSmstype().isEmpty();
        boolean smsRatePackageConfigured = plan.getSmsRatePackageGroup() != null && plan.getSmsRatePackageGroup() > 0;

        boolean isEnabled = smsFlagEnabled && smsQuotaPresent && smsUnitSpecified && smsRatePackageConfigured;

        log.debug("[PLAN-VOICE-CHECK] PlanId: {}, smsFlag: {}, smsQuota: {}, smsUnit: {},smsRatePackageGroup: {}, isEnabled: {}",
                plan.getId(), smsFlagEnabled, smsQuotaPresent, smsUnitSpecified, smsRatePackageConfigured, isEnabled);

        return isEnabled;
    }

    /**
     * DTO for plan resolution result.
     * Contains resolved plan and associated metadata.
     */
    public PlanResolutionResult resolveSmsplan(String subscriberId, String callingNumber) {
        try {
            List<CustPlanMappping> custPlanMappingList = custPlanMappingRepository.findByCustid(Integer.parseInt(subscriberId));
            if (custPlanMappingList == null || custPlanMappingList.isEmpty()) throw new IllegalArgumentException("No plan mapping found for subscriber: " + subscriberId);

            // Step 2: Sort by priority (descending: highest priority first)
            // Priority: 100 (highest) -> 99 -> 98 -> ... (lowest)
            List<CustPlanMappping> sortedMappings = sortByPriority(custPlanMappingList);

            log.debug("[PLAN-RESOLVE] Sorted mappings by priority for subscriber: {}", subscriberId);
            sortedMappings.forEach(m -> log.debug("[PLAN-RESOLVE] Priority: {}, PlanId: {}",
                    m.getPriority(), m.getPlanId()));

            // Step 3: Iterate through sorted mappings and find first plan with voice enabled
            for (CustPlanMappping custPlanMapping : sortedMappings) {
                PostpaidPlan plan = postpaidPlanRepository.findById(custPlanMapping.getPlanId())
                        .orElse(null);

                if (plan == null) {
                    log.warn("[PLAN-RESOLVE] Plan not found for planId: {}, skipping",
                            custPlanMapping.getPlanId());
                    continue;
                }

                // Check if SMS service is enabled for this plan
                if (isSmsPlanEnabled(plan)) {
                    log.info("Resolved SMS plan: subscriber={}, plan={}, smsRatePackageGroup={}",
                            subscriberId, plan.getId(), plan.getSmsRatePackageGroup());

                    // Resolve rate package for the calling number
                    RatePackageResolutionResult result = resolveRatePackage(plan.getSmsRatePackageGroup(), callingNumber);
                    if (result == null) {
                        log.error("[PLAN-RESOLVE] Failed to resolve rate package: subscriber={}, packageGroupId={}",
                                subscriberId, plan.getSmsRatePackageGroup());
                        continue;
                    }

                    RatePackageGroupMapping monetaryRatePackageGroupMapping = result.getMonetaryMapping();
                    RatePackageGroupMapping nonMonetaryRatePackageGroupMapping = result.getNonMonetaryMapping();
                    String zone = result.getZone();

                    // Load MONETARY rate package
                    RatePackage monetaryRatePackage = ratePackageRepo.findById(monetaryRatePackageGroupMapping.getRatePackageId()).orElse(null);
                    if (monetaryRatePackage == null) {
                        log.error("[PLAN-RESOLVE] MONETARY rate package not found: {}", monetaryRatePackageGroupMapping.getRatePackageId());
                        continue;
                    }
                    log.debug("[PLAN-RESOLVE] Resolved rate package: zone={}, ratePackageId={}", zone, monetaryRatePackage.getId());
                    cacheService.putRatePackage(monetaryRatePackage.getId(), monetaryRatePackage);

                    return PlanResolutionResult.builder()
                            .plan(plan)
                            .packageGroupId(plan.getVoiceRatePackageGroup())
                            .custPlanMapping(custPlanMapping)
                            .nonMonetaryRatePackageGroupMapping(nonMonetaryRatePackageGroupMapping)
                            .monetaryRatePackageGroupMapping(monetaryRatePackageGroupMapping)
                            .ratePackage(monetaryRatePackage)
                            .zone(zone)
                            .build();
                } else {
                    log.error("[PLAN-RESOLVE] No sms plan found for subscriber: {}", subscriberId);
                }
            }

            // Step 4: No voice plan found in any priority level
            log.error("[PLAN-RESOLVE] No sms plan found for subscriber: {}", subscriberId);
            throw new IllegalArgumentException(
                    "No sms plan found for subscriber: " + subscriberId +
                            ". All plans either don't exist or have sms disabled.");
        } catch (Exception e) {
            log.error("Error resolving SMS plan for subscriber: {}", subscriberId, e);
            return null;
        }
    }

    /**
     * Resolve rate package for a given package group and calling number.
     * Finds appropriate zone and returns both MONETARY and NON_MONETARY rate package mappings.
     * 
     * @param packageGroupId The package group ID
     * @param callingNumber The called/destination number
     * @return RatePackageResolutionResult with mappings and zone, or null if resolution fails
     */
    private RatePackageResolutionResult resolveRatePackage(Long packageGroupId, String callingNumber) {
        try {
            // Get zone for called number
            String zone = zoneLookupService.getZoneForNumber(packageGroupId, callingNumber);
            if (zone == null) {
                log.warn("[PLAN-RESOLVE] No zone found for calledNumber: {}", callingNumber);
                return null;
            }

            // Get zone entity
            Zone zoneEntity = zoneRepository.findByZoneName(zone).orElse(null);
            if (zoneEntity == null) {
                log.warn("[PLAN-RESOLVE] Zone entity not found: {}", zone);
                return null;
            }

            // Get rate package group mapping
            List<RatePackageGroupMapping> mappings = ratePackageGroupMappingRepo.findAllByGroupIdAndZoneMappingId(
                    packageGroupId, zoneEntity.getZoneId());
            if (mappings == null || mappings.isEmpty()) {
                log.warn("[PLAN-RESOLVE] No rate package mapping(s) found for packageGroupId: {}, zoneId: {}",
                        packageGroupId, zoneEntity.getZoneId());
                return null;
            }

            RatePackageGroupMapping nonMonetaryMapping = mappings.stream()
                    .filter(m -> m.getPackageType() == PackageType.NON_MONETARY)
                    .findFirst()
                    .orElse(null);

            RatePackageGroupMapping monetaryMapping = mappings.stream()
                    .filter(m -> m.getPackageType() == PackageType.MONETARY)
                    .findFirst()
                    .orElse(null);

            // MONETARY mapping must exist
            if (monetaryMapping == null || monetaryMapping.getRatePackageId() == null) {
                log.error("[PLAN-RESOLVE] No MONETARY mapping found for zone: {}", zone);
                return null;
            }

            return RatePackageResolutionResult.builder()
                    .monetaryMapping(monetaryMapping)
                    .nonMonetaryMapping(nonMonetaryMapping)
                    .zone(zone)
                    .build();

        } catch (Exception e) {
            log.error("[PLAN-RESOLVE] Error resolving rate package: packageGroupId={}, callingNumber={}",
                    packageGroupId, callingNumber, e);
            return null;
        }
    }


    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    @Builder
    public static class PlanResolutionResult {
        public PostpaidPlan plan;
        public Long packageGroupId;
        public CustPlanMappping custPlanMapping;
        public RatePackageGroupMapping nonMonetaryRatePackageGroupMapping;
        public RatePackageGroupMapping monetaryRatePackageGroupMapping;
        public RatePackage ratePackage;
        public String zone;

        // Helper methods
        public boolean hasNonMonetaryQuota() {
            return nonMonetaryRatePackageGroupMapping != null;
        }

        public PulseConfiguration getNonMonetaryPulseConfig() {
            return nonMonetaryRatePackageGroupMapping != null
                    ? PulseConfiguration.fromMapping(nonMonetaryRatePackageGroupMapping)
                    : null;
        }

        public PulseConfiguration getMonetaryPulseConfig() {
            return monetaryRatePackageGroupMapping != null
                    ? PulseConfiguration.fromRatePackage(ratePackage)
                    : null;
        }
    }

    /**
     * Result object for rate package resolution.
     * Contains both MONETARY and NON_MONETARY mappings with zone information.
     */
    @Data
    @AllArgsConstructor
    @Builder
    public static class RatePackageResolutionResult {
        private final RatePackageGroupMapping monetaryMapping;
        private final RatePackageGroupMapping nonMonetaryMapping;
        private final String zone;
    }
}
