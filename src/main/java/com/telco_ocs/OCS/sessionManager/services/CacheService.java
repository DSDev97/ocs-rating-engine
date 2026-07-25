package com.telco_ocs.OCS.sessionManager.services;

import com.telco_ocs.OCS.balanceService.model.Balance;
import com.telco_ocs.OCS.balanceService.repository.BalanceRepository;
import com.telco_ocs.OCS.ratingengine.model.PulseManagement;
import com.telco_ocs.OCS.ratingengine.model.RatePackage;
import com.telco_ocs.OCS.ratingengine.model.RatePackageGroup;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageGroupRepo;
import com.telco_ocs.OCS.ratingengine.repos.RatePackageRepo;
import com.telco_ocs.OCS.sessionManager.model.CallSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RMapCache;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.ZoneId;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@Service
@RequiredArgsConstructor
@Slf4j
public class CacheService {

    private final RedissonClient redissonClient;

    // L1 Cache - In-Memory Maps
    private final Map<String, Balance> balanceL1Cache = new ConcurrentHashMap<>();
    private final Map<String, CallSession> sessionL1Cache = new ConcurrentHashMap<>();
    private final Map<Long, RatePackage> ratePackageL1Cache = new ConcurrentHashMap<>();
    private final Map<Long, RatePackageGroup> ratePackageGroupL1Cache = new ConcurrentHashMap<>();
    private final Map<Long, PulseManagement> pulseL1Cache = new ConcurrentHashMap<>();

    private final BalanceRepository balanceRepository;
    private final RatePackageRepo ratePackageRepo;
    private final RatePackageGroupRepo ratePackageGroupRepo;

    @Value("${cache.l1.max-size:10000}")
    private int L1_MAX_SIZE;

    @Value("${cache.l2.ttl-seconds:3600}")
    private long L2_TTL_SECONDS;

    // Balance Cache Operations
//    @Transactional(readOnly = true)
//    public Balance getBalance(String customerId) {
//        Balance balance = balanceL1Cache.get(customerId);
//        if (balance != null) {
//            log.debug("L1 Cache hit for balance: {}", customerId);
//            if (isCacheFresh(balance)) return balance;
//
//            log.debug("L1 Cache stale for balance: {}", customerId);
//            balanceL1Cache.remove(customerId); // Remove stale entry
//        }
//
//        RMapCache<String, Balance> l2Cache = redissonClient.getMapCache("balance");
//        balance = l2Cache.get(customerId);
//        if (balance != null) {
//            log.debug("L2 Cache hit for balance: {}", customerId);
//            if (isCacheFresh(balance)){
//                putBalanceL1(customerId, balance);
//                return balance;
//            }
//            log.debug("L1 Cache stale for balance: {}", customerId);
//            l2Cache.remove(customerId);
//        }
//
//        log.debug("Cache miss for balance: {}", customerId);
//        balance = balanceRepository.findByCustomerIdAndPlanId(customerId).orElse(null);
//        if(balance != null) putBalance(customerId, balance);
//        return balance;
//    }

    public void putBalance(String customerId, Balance balance) {
        putBalanceL1(customerId, balance);
        RMapCache<String, Balance> l2Cache = redissonClient.getMapCache("balance");
        l2Cache.put(customerId, balance, L2_TTL_SECONDS, TimeUnit.SECONDS);
    }

    public void evictBalance(String customerId) {
        balanceL1Cache.remove(customerId);
        RMapCache<String, Balance> l2Cache = redissonClient.getMapCache("balance");
        l2Cache.remove(customerId);
    }

    public void invalidateBalance(String customerId) {
        evictBalance(customerId);
        log.debug("Balance cache invalidated for customer: {}", customerId);
    }

    // Session Cache Operations
    public CallSession getSession(String sessionId) {
        CallSession session = sessionL1Cache.get(sessionId);
        if (session != null) {
            log.debug("L1 Cache hit for session: {}", sessionId);
            return session;
        }

        RMapCache<String, CallSession> l2Cache = redissonClient.getMapCache("session");
        session = l2Cache.get(sessionId);
        if (session != null) {
            log.debug("L2 Cache hit for session: {}", sessionId);
            putSessionL1(sessionId, session);
            return session;
        }

        log.debug("Cache miss for session: {}", sessionId);
        return null;
    }

    public void putSession(String sessionId, CallSession session) {
        putSessionL1(sessionId, session);
        RMapCache<String, CallSession> l2Cache = redissonClient.getMapCache("session");
        l2Cache.put(sessionId, session, L2_TTL_SECONDS, TimeUnit.SECONDS);
    }

    public void evictSession(String sessionId) {
        sessionL1Cache.remove(sessionId);
        RMapCache<String, CallSession> l2Cache = redissonClient.getMapCache("session");
        l2Cache.remove(sessionId);
    }

    // Rate Package Cache Operations
    public Optional<RatePackage> getRatePackage(Long packageId) {
        AtomicReference<RatePackage> ratePackage = new AtomicReference<>(ratePackageL1Cache.get(packageId));
        if (ratePackage.get() != null) {
            log.debug("L1 Cache hit for rate package: {}", packageId);
            return Optional.of(ratePackage.get());
        }

        RMapCache<Long, RatePackage> l2Cache = redissonClient.getMapCache("ratePackage");
        ratePackage.set(l2Cache.get(packageId));
        if (ratePackage.get() != null) {
            log.debug("L2 Cache hit for rate package: {}", packageId);
            putRatePackageL1(packageId, ratePackage.get());
            return Optional.of(ratePackage.get());
        }

        log.debug("Cache miss for rate package: {}", packageId);

        ratePackageRepo.findById(packageId).ifPresent(e -> {
            putRatePackage(e.getId(), e);
            putRatePackageL1(e.getId(), e);
            ratePackage.set(e);
        });
        return Optional.of(ratePackage.get());
    }

    public void putRatePackage(Long packageId, RatePackage ratePackage) {
        putRatePackageL1(packageId, ratePackage);
        RMapCache<Long, RatePackage> l2Cache = redissonClient.getMapCache("ratePackage");
        l2Cache.put(packageId, ratePackage, L2_TTL_SECONDS, TimeUnit.SECONDS);
    }

    public void evictRatePackage(Long packageId) {
        ratePackageL1Cache.remove(packageId);
        RMapCache<Long, RatePackage> l2Cache = redissonClient.getMapCache("ratePackage");
        l2Cache.remove(packageId);
    }

    // Rate Package Group Cache Operations
    public Optional<RatePackageGroup> getRatePackageGroup(Long groupId) {
        AtomicReference<RatePackageGroup> group = new AtomicReference<>(ratePackageGroupL1Cache.get(groupId));
        if (group.get() != null) {
            log.debug("L1 Cache hit for rate package group: {}", groupId);
            return Optional.of(group.get());
        }

        RMapCache<Long, RatePackageGroup> l2Cache = redissonClient.getMapCache("ratePackageGroup");
        group.set(l2Cache.get(groupId));
        if (group.get() != null) {
            log.debug("L2 Cache hit for rate package group: {}", groupId);
            putRatePackageGroupL1(groupId, group.get());
            return Optional.of(group.get());
        }

        log.debug("Cache miss for rate package group: {}", groupId);

        ratePackageGroupRepo.findById(groupId).ifPresent(e -> {
            putRatePackageGroup(e.getGroupId(), e);
            putRatePackageGroupL1(e.getGroupId(), e);
            group.set(e);
        });
        return Optional.of(group.get());
    }

    public void putRatePackageGroup(Long groupId, RatePackageGroup group) {
        putRatePackageGroupL1(groupId, group);
        RMapCache<Long, RatePackageGroup> l2Cache = redissonClient.getMapCache("ratePackageGroup");
        l2Cache.put(groupId, group, L2_TTL_SECONDS, TimeUnit.SECONDS);
    }

    public void evictRatePackageGroup(Long groupId) {
        ratePackageGroupL1Cache.remove(groupId);
        RMapCache<Long, RatePackageGroup> l2Cache = redissonClient.getMapCache("ratePackageGroup");
        l2Cache.remove(groupId);
    }

    // Pulse Cache Operations
    public PulseManagement getPulse(Long pulseId) {
        PulseManagement pulse = pulseL1Cache.get(pulseId);
        if (pulse != null) {
            log.debug("L1 Cache hit for pulse: {}", pulseId);
            return pulse;
        }

        RMapCache<Long, PulseManagement> l2Cache = redissonClient.getMapCache("pulse");
        pulse = l2Cache.get(pulseId);
        if (pulse != null) {
            log.debug("L2 Cache hit for pulse: {}", pulseId);
            putPulseL1(pulseId, pulse);
            return pulse;
        }

        log.debug("Cache miss for pulse: {}", pulseId);
        return null;
    }

    public void putPulse(Long pulseId, PulseManagement pulse) {
        putPulseL1(pulseId, pulse);
        RMapCache<Long, PulseManagement> l2Cache = redissonClient.getMapCache("pulse");
        l2Cache.put(pulseId, pulse, L2_TTL_SECONDS, TimeUnit.SECONDS);
    }

    public void evictPulse(Long pulseId) {
        pulseL1Cache.remove(pulseId);
        RMapCache<Long, PulseManagement> l2Cache = redissonClient.getMapCache("pulse");
        l2Cache.remove(pulseId);
    }

    // L1 Cache Management
    private void putBalanceL1(String key, Balance value) {
        if (balanceL1Cache.size() >= L1_MAX_SIZE) {
            balanceL1Cache.clear();
        }
        balanceL1Cache.put(key, value);
    }

    private void putSessionL1(String key, CallSession value) {
        if (sessionL1Cache.size() >= L1_MAX_SIZE) {
            sessionL1Cache.clear();
        }
        sessionL1Cache.put(key, value);
    }

    private void putRatePackageL1(Long key, RatePackage value) {
        if (ratePackageL1Cache.size() >= L1_MAX_SIZE) {
            ratePackageL1Cache.clear();
        }
        ratePackageL1Cache.put(key, value);
    }

    private void putRatePackageGroupL1(Long key, RatePackageGroup value) {
        if (ratePackageGroupL1Cache.size() >= L1_MAX_SIZE) {
            ratePackageGroupL1Cache.clear();
        }
        ratePackageGroupL1Cache.put(key, value);
    }

    private void putPulseL1(Long key, PulseManagement value) {
        if (pulseL1Cache.size() >= L1_MAX_SIZE) {
            pulseL1Cache.clear();
        }
        pulseL1Cache.put(key, value);
    }

    public void clearAllCaches() {
        balanceL1Cache.clear();
        sessionL1Cache.clear();
        ratePackageL1Cache.clear();
        ratePackageGroupL1Cache.clear();
        pulseL1Cache.clear();
        
        redissonClient.getMapCache("balance").clear();
        redissonClient.getMapCache("session").clear();
        redissonClient.getMapCache("ratePackage").clear();
        redissonClient.getMapCache("ratePackageGroup").clear();
        redissonClient.getMapCache("pulse").clear();
        
        log.info("All caches cleared");
    }

    private boolean isCacheFresh(Balance balance) {
        if (balance == null || balance.getUpdatedAt() == null) {
            return false;
        }

        long cacheAge = System.currentTimeMillis() - balance.getUpdatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long maxCacheAge = 30000; // 30 seconds - configurable

        return cacheAge <= maxCacheAge;
    }
}
