package com.telco_ocs.OCS.sessionManager.config;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

@Component
public class SessionLocker {
    private final ConcurrentMap<String, Semaphore> sessionLocks = new ConcurrentHashMap<>();

    public <T> T executeWithLock(String sessionId, Supplier<T> operation) {
        Semaphore lock = sessionLocks.computeIfAbsent(sessionId, k -> new Semaphore(1));
        try {
            if (lock.tryAcquire(5, TimeUnit.SECONDS)) {
                try {
                    return operation.get();
                } finally {
                    lock.release();
                }
            } else {
                throw new RuntimeException("Timeout acquiring lock for session: " + sessionId);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted while waiting for session lock", e);
        }
    }
}
