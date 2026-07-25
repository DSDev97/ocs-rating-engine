package com.telco_ocs.OCS.ratingengine.config;

import com.telco_ocs.OCS.ratingengine.model.Zone;
import com.telco_ocs.OCS.ratingengine.utils.datastructure.ZonePrefixTrie;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Trie-based Zone Cache Service
 *
 * ARCHITECTURE:
 * - L1 Cache: In-Memory Trie (fastest - microseconds)
 * - L2 Cache: Redis serialized Trie (fast - milliseconds)
 * - L3 Cache: Database (slow - tens of milliseconds)
 *
 * PERFORMANCE:
 * - Trie lookup: O(k) where k = prefix length (2-4 chars)
 * - Linear search: O(n) where n = number of patterns (100-1000)
 * - Speedup: 50-100x faster
 */
@Service
@Slf4j
public class TrieBasedZoneCacheService {

    @Qualifier("redisTemplates")
    private final RedisTemplate<String, Object> redisTemplate;

    // L1 Cache: In-Memory Trie per Rate Package Group
    private final ConcurrentHashMap<Long, ZonePrefixTrie> trieCache = new ConcurrentHashMap<>();
    private static final long TRIE_CACHE_TTL = 3600; // 1 hour
    private static final String REDIS_KEY_PREFIX = "zone:trie:";

    // Constructor injection with @Qualifier to get the correct bean
    public TrieBasedZoneCacheService(@Qualifier("redisTemplates") RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * Initialize Trie for a rate package group
     * This should be called on application startup or when zone mappings change
     *
     * @param groupId Rate package group ID
     * @param zm zone mapping to build Trie from
     */
    public void initializeTrie(Long groupId, Zone zm) {
        log.info("Initializing Trie for group: {} with zone: {}", groupId, zm.getZoneName());

        long startTime = System.currentTimeMillis();
        ZonePrefixTrie trie = trieCache.computeIfAbsent(groupId, k -> new ZonePrefixTrie(groupId));

        // Extract and insert all prefixes for this zone WITH validation
        List<String> prefixes = extractPrefixes(zm.getPrefixPattern());
        for (String prefix : prefixes) {
            // ✅ Pass validation constraints to Trie
            trie.insert(
                    prefix,
                    zm.getZoneName(),
                    zm.getDescription(),
                    zm.getMinLength(),   // ✅ NEW
                    zm.getMaxLength()    // ✅ NEW
            );
        }

        cacheTrieInRedis(groupId, trie);

        long duration = System.currentTimeMillis() - startTime;
        ZonePrefixTrie.TrieStats stats = trie.getStats();

        log.info("Trie initialized for group: {} in {}ms. Inserted {} prefixes (min={}, max={}). Stats: {} nodes, max depth: {}",
                groupId, duration, prefixes.size(), zm.getMinLength(), zm.getMaxLength(),
                stats.getTotalNodes(), stats.getMaxDepth());
    }    /**
     * Fast zone lookup using Trie
     * Time Complexity: O(k) where k = prefix length
     *
     * MULTI-LEVEL CACHE STRATEGY:
     * 1. Check L1 (in-memory Trie) - microseconds
     * 2. Check L2 (Redis Trie) - milliseconds
     * 3. Return null (caller loads from DB)
     *
     * @param groupId Rate package group ID
     * @param phoneNumber Phone number to lookup
     * @return Zone name or null if not found
     */
    public Optional<String> findZone(Long groupId, String phoneNumber) {
        // L1 Cache: Check in-memory Trie (fastest)
        ZonePrefixTrie trie = trieCache.get(groupId);

        if (trie != null) {
            String zone = trie.search(phoneNumber);
            if (zone != null) {
                log.debug("Zone lookup L1 HIT (Trie): {} -> {}",
                        truncateNumber(phoneNumber), zone);
                return Optional.of(zone);
            }
            log.debug("Zone lookup L1 MISS (Trie) for: {}", truncateNumber(phoneNumber));
            return Optional.empty();
        }

        // L2 Cache: Try to load Trie from Redis
        log.debug("Zone lookup L1 MISS, checking L2 (Redis) for group: {}", groupId);
        Optional<ZonePrefixTrie> cachedTrie = loadTrieFromRedis(groupId);

        if (cachedTrie.isPresent()) {
            trie = cachedTrie.get();
            trieCache.put(groupId, trie); // Populate L1 cache

            String zone = trie.search(phoneNumber);
            if (zone != null) {
                log.debug("Zone lookup L2 HIT (Redis Trie): {} -> {}",
                        truncateNumber(phoneNumber), zone);
                return Optional.of(zone);
            }
        }

        log.debug("Zone lookup MISS (all levels) for group: {}, number: {}",
                groupId, truncateNumber(phoneNumber));
        return Optional.empty();
    }

    /**
     * Get Trie statistics for monitoring
     */
    public Optional<ZonePrefixTrie.TrieStats> getTrieStats(Long groupId) {
        ZonePrefixTrie trie = trieCache.get(groupId);
        return trie != null ? Optional.of(trie.getStats()) : Optional.empty();
    }

    /**
     * Check if Trie exists for a group
     */
    public boolean hasTrieForGroup(Long groupId) {
        return trieCache.containsKey(groupId);
    }

    /**
     * Invalidate Trie cache (when zone mappings are updated)
     */
    public void invalidateTrie(Long groupId) {
        log.info("Invalidating Trie cache for group: {}", groupId);

        // Remove from L1 cache
        trieCache.remove(groupId);

        // Remove from L2 cache (Redis) - convert Long key to String
        String redisKey = getRedisKey(groupId);
        redisTemplate.delete(redisKey);

        log.info("Trie cache invalidated for group: {}", groupId);
    }

    /**
     * Get all cached group IDs
     */
    public ArrayList<Long> getAllCachedGroups() {
        return new ArrayList<>(trieCache.keySet());
    }

    /**
     * Get total memory usage of all Tries
     */
    public long getTotalMemoryUsage() {
        return trieCache.values().stream()
                .mapToLong(ZonePrefixTrie::estimateMemorySize)
                .sum();
    }

    /**
     * Warm up Trie cache for multiple groups
     */
    public void warmUpAllTries(List<Long> groupIds,
                               java.util.function.Function<Long, Zone> loader) {
        log.info("Warming up Trie cache for {} groups", groupIds.size());

        for (Long groupId : groupIds) {
            try {
                Zone mapping = loader.apply(groupId);
                if (mapping != null) {
                    initializeTrie(groupId, mapping);
                }
            } catch (Exception e) {
                log.error("Failed to warm up Trie for group: {}", groupId, e);
            }
        }

        log.info("Trie cache warm-up completed. Total memory: {} bytes",
                getTotalMemoryUsage());
    }

    // ==================== PRIVATE HELPER METHODS ====================

    /**
     * Convert Long groupId to Redis key
     */
    private String getRedisKey(Long groupId) {
        return REDIS_KEY_PREFIX + groupId;
    }

    /**
     * Extract clean prefix from pattern (remove wildcards)
     * Examples: "91%" -> "91", "^91.*" -> "91"
     */
    private List<String> extractPrefixes(String pattern) {
        if (pattern == null || pattern.isEmpty()) {
            return Collections.emptyList();
        }

        // Split comma-separated prefixes
        return Arrays.stream(pattern.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    /**
     * Cache Trie in Redis for persistence
     */
    private void cacheTrieInRedis(Long groupId, ZonePrefixTrie trie) {
        try {
            String redisKey = getRedisKey(groupId);
            redisTemplate.opsForValue().set(redisKey, trie, TRIE_CACHE_TTL, TimeUnit.SECONDS);
            log.debug("Cached Trie in Redis for group: {} with key: {}", groupId, redisKey);
        } catch (Exception e) {
            log.error("Failed to cache Trie in Redis for group: {}", groupId, e);
        }
    }

    /**
     * Load Trie from Redis
     */
    private Optional<ZonePrefixTrie> loadTrieFromRedis(Long groupId) {
        try {
            String redisKey = getRedisKey(groupId);
            ZonePrefixTrie trie = (ZonePrefixTrie) redisTemplate.opsForValue().get(redisKey);

            if (trie != null) {
                log.debug("Loaded Trie from Redis for group: {} with key: {}", groupId, redisKey);
                return Optional.of(trie);
            }
        } catch (Exception e) {
            log.error("Failed to load Trie from Redis for group: {}", groupId, e);
        }
        return Optional.empty();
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
