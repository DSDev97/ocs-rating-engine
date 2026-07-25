package com.telco_ocs.OCS.sessionManager.services;

import com.telco_ocs.OCS.ratingengine.model.RatePackage;
import com.telco_ocs.OCS.ratingengine.model.RatePackageGroup;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageGroupRepo;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RMapCache;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@Service
@RequiredArgsConstructor
@Slf4j
public class SmsCacheService {

    private final RedissonClient redissonClient;
    private final RatePackageRepo ratePackageRepo;
    private final RatePackageGroupRepo ratePackageGroupRepo;

    private final Map<Long, RatePackage> ratePackageL1Cache = new ConcurrentHashMap<>();
    private final Map<Long, RatePackageGroup> ratePackageGroupL1Cache = new ConcurrentHashMap<>();

    private static final int L1_MAX_SIZE = 10000;
    private static final long L2_TTL_SECONDS = 3600;

    public Optional<RatePackage> getRatePackage(Long packageId) {
        AtomicReference<RatePackage> ratePackage = new AtomicReference<>(ratePackageL1Cache.get(packageId));
        if (ratePackage.get() != null) {
            log.debug("SMS L1 Cache hit for rate package: {}", packageId);
            return Optional.of(ratePackage.get());
        }

        RMapCache<Long, RatePackage> l2Cache = redissonClient.getMapCache("smsRatePackage");
        ratePackage.set(l2Cache.get(packageId));
        if (ratePackage.get() != null) {
            log.debug("SMS L2 Cache hit for rate package: {}", packageId);
            putRatePackageL1(packageId, ratePackage.get());
            return Optional.of(ratePackage.get());
        }

        log.debug("SMS Cache miss for rate package: {}", packageId);
        ratePackageRepo.findById(packageId).ifPresent(e -> {
            putRatePackage(e.getId(), e);
            ratePackage.set(e);
        });
        return Optional.ofNullable(ratePackage.get());
    }

    public void putRatePackage(Long packageId, RatePackage ratePackage) {
        putRatePackageL1(packageId, ratePackage);
        RMapCache<Long, RatePackage> l2Cache = redissonClient.getMapCache("smsRatePackage");
        l2Cache.put(packageId, ratePackage, L2_TTL_SECONDS, TimeUnit.SECONDS);
    }

    public void evictRatePackage(Long packageId) {
        ratePackageL1Cache.remove(packageId);
        redissonClient.getMapCache("smsRatePackage").remove(packageId);
    }

    public Optional<RatePackageGroup> getRatePackageGroup(Long groupId) {
        AtomicReference<RatePackageGroup> group = new AtomicReference<>(ratePackageGroupL1Cache.get(groupId));
        if (group.get() != null) {
            log.debug("SMS L1 Cache hit for rate package group: {}", groupId);
            return Optional.of(group.get());
        }

        RMapCache<Long, RatePackageGroup> l2Cache = redissonClient.getMapCache("smsRatePackageGroup");
        group.set(l2Cache.get(groupId));
        if (group.get() != null) {
            log.debug("SMS L2 Cache hit for rate package group: {}", groupId);
            putRatePackageGroupL1(groupId, group.get());
            return Optional.of(group.get());
        }

        log.debug("SMS Cache miss for rate package group: {}", groupId);
        ratePackageGroupRepo.findById(groupId).ifPresent(e -> {
            putRatePackageGroup(e.getGroupId(), e);
            group.set(e);
        });
        return Optional.ofNullable(group.get());
    }

    public void putRatePackageGroup(Long groupId, RatePackageGroup group) {
        putRatePackageGroupL1(groupId, group);
        RMapCache<Long, RatePackageGroup> l2Cache = redissonClient.getMapCache("smsRatePackageGroup");
        l2Cache.put(groupId, group, L2_TTL_SECONDS, TimeUnit.SECONDS);
    }

    public void evictRatePackageGroup(Long groupId) {
        ratePackageGroupL1Cache.remove(groupId);
        redissonClient.getMapCache("smsRatePackageGroup").remove(groupId);
    }

    private void putRatePackageL1(Long key, RatePackage value) {
        if (ratePackageL1Cache.size() >= L1_MAX_SIZE) ratePackageL1Cache.clear();
        ratePackageL1Cache.put(key, value);
    }

    private void putRatePackageGroupL1(Long key, RatePackageGroup value) {
        if (ratePackageGroupL1Cache.size() >= L1_MAX_SIZE) ratePackageGroupL1Cache.clear();
        ratePackageGroupL1Cache.put(key, value);
    }
}
