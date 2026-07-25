package com.telco_ocs.OCS.ratingengine.utils.datastructure;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import java.io.Serializable;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
public class ZonePrefixTrie implements Serializable {

    private static final long serialVersionUID = 1L;

    private final TrieNode root;
    private final Long groupId;

    public ZonePrefixTrie(Long groupId) {
        this.root = new TrieNode();
        this.groupId = groupId;
    }

    /**
     * TrieNode with validation metadata
     */
    @Data
    public static class TrieNode implements Serializable {
        private static final long serialVersionUID = 1L;

        private Map<Character, TrieNode> children = new ConcurrentHashMap<>();
        private String zoneName;
        private String prefixPattern;
        private String description;
        private boolean isEndOfPrefix;
        private int priority;

        // ✅ NEW: Validation fields
        private Integer minLength;
        private Integer maxLength;

        public TrieNode() {
            this.isEndOfPrefix = false;
            this.priority = 0;
        }

        /**
         * Validate if number length is acceptable for this zone
         */
        public boolean isValidLength(int numberLength) {
            if (minLength != null && numberLength < minLength) {
                return false;
            }
            if (maxLength != null && numberLength > maxLength) {
                return false;
            }
            return true;
        }
    }

    /**
     * Insert with validation constraints
     *
     * @param prefix The phone number prefix
     * @param zoneName The zone name
     * @param description Optional description
     * @param minLength Minimum valid number length (null = no min)
     * @param maxLength Maximum valid number length (null = no max)
     */
    public void insert(String prefix, String zoneName, String description,
                       Integer minLength, Integer maxLength) {
        if (prefix == null || prefix.isEmpty()) {
            log.warn("Cannot insert null or empty prefix");
            return;
        }

        TrieNode current = root;
        int depth = 0;

        for (char digit : prefix.toCharArray()) {
            current.children.putIfAbsent(digit, new TrieNode());
            current = current.children.get(digit);
            depth++;
        }

        // Store zone info AND validation constraints
        current.isEndOfPrefix = true;
        current.zoneName = zoneName;
        current.prefixPattern = prefix;
        current.description = description;
        current.priority = depth;
        current.minLength = minLength;  // ✅ NEW
        current.maxLength = maxLength;  // ✅ NEW

        log.debug("Inserted prefix: {} -> {} (priority: {}, minLen: {}, maxLen: {})",
                prefix, zoneName, depth, minLength, maxLength);
    }

    /**
     * Search with LENGTH VALIDATION
     *
     * Strategy:
     * 1. Find longest matching prefix (as before)
     * 2. Validate that the FULL number length meets zone constraints
     * 3. Return zone only if BOTH prefix AND length match
     *
     * @param phoneNumber The complete phone number
     * @return Zone name or null if not found or validation fails
     */
    public String search(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.isEmpty()) {
            return null;
        }

        int numberLength = phoneNumber.length();
        TrieNode current = root;
        String lastMatchedZone = null;
        int lastMatchedPriority = -1;
        // ✅ NEW: Track the actual node

        // Find longest matching prefix
        for (int i = 0; i < phoneNumber.length(); i++) {
            char digit = phoneNumber.charAt(i);

            if (!current.children.containsKey(digit)) {
                break;
            }

            current = current.children.get(digit);

            if (current.isEndOfPrefix) {
                // ✅ NEW: Validate length BEFORE accepting this zone
                if (current.isValidLength(numberLength)) {
                    if (current.priority > lastMatchedPriority) {
                        lastMatchedZone = current.zoneName;
                        lastMatchedPriority = current.priority;

                        log.trace("Found valid zone match: {} at prefix length {} (number len: {}, min: {}, max: {})",
                                lastMatchedZone, i + 1, numberLength,
                                current.minLength, current.maxLength);
                    }
                } else {
                    log.trace("Zone {} matched prefix but failed length validation (number len: {}, min: {}, max: {})",
                            current.zoneName, numberLength, current.minLength, current.maxLength);
                }
            }
        }

        if (lastMatchedZone != null) {
            log.debug("Zone lookup for {} (len={}): {} (priority: {})",
                    truncateNumber(phoneNumber), numberLength,
                    lastMatchedZone, lastMatchedPriority);
        } else {
            log.debug("No valid zone match for: {} (len={})",
                    truncateNumber(phoneNumber), numberLength);
        }

        return lastMatchedZone;
    }

    /**
     * Search with detailed result including validation info
     */
    public SearchResult searchWithDetails(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.isEmpty()) {
            return new SearchResult(null, false, "Empty phone number");
        }

        int numberLength = phoneNumber.length();
        TrieNode current = root;
        TrieNode bestMatch = null;
        int bestPriority = -1;

        for (int i = 0; i < phoneNumber.length(); i++) {
            char digit = phoneNumber.charAt(i);

            if (!current.children.containsKey(digit)) {
                break;
            }

            current = current.children.get(digit);

            if (current.isEndOfPrefix && current.priority > bestPriority) {
                bestMatch = current;
                bestPriority = current.priority;
            }
        }

        if (bestMatch == null) {
            return new SearchResult(null, false, "No prefix match found");
        }

        if (!bestMatch.isValidLength(numberLength)) {
            return new SearchResult(
                    bestMatch.zoneName,
                    false,
                    String.format("Length validation failed (len=%d, min=%d, max=%d)",
                            numberLength, bestMatch.minLength, bestMatch.maxLength)
            );
        }

        return new SearchResult(bestMatch.zoneName, true, "Valid");
    }

    @Data
    @AllArgsConstructor
    public static class SearchResult {
        private String zoneName;
        private boolean valid;
        private String validationMessage;
    }

    // Keep existing methods: hasPrefix, getAllPrefixes, getStats, etc.

    private String truncateNumber(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.length() <= 6) {
            return phoneNumber;
        }
        return phoneNumber.substring(0, 6) + "***";
    }

    // ... rest of existing methods (getStats, clear, estimateMemorySize, etc.)

    public TrieStats getStats() {
        TrieStats stats = new TrieStats();
        stats.setGroupId(groupId);
        collectStats(root, 0, stats);
        return stats;
    }

    private void collectStats(TrieNode node, int depth, TrieStats stats) {
        stats.setTotalNodes(stats.getTotalNodes() + 1);
        stats.setMaxDepth(Math.max(stats.getMaxDepth(), depth));

        if (node.isEndOfPrefix) {
            stats.setTotalPrefixes(stats.getTotalPrefixes() + 1);
        }

        for (TrieNode child : node.children.values()) {
            collectStats(child, depth + 1, stats);
        }
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    @Builder
    public static class TrieStats {
        private Long groupId;
        private Integer totalNodes = 0;
        private Integer totalPrefixes = 0;
        private Integer maxDepth = 0;
        private Boolean cached;
    }

    public void clear() {
        root.children.clear();
        log.info("Cleared all entries from Trie for group: {}", groupId);
    }

    public long estimateMemorySize() {
        TrieStats stats = getStats();
        return stats.totalNodes * 250L; // Increased from 200 due to additional fields
    }
}
