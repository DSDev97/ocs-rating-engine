package com.telco_ocs.OCS.balanceService.service;

import lombok.extern.slf4j.Slf4j;
import org.hibernate.StaleObjectStateException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;

import javax.persistence.OptimisticLockException;
import java.util.function.Supplier;

/**
 * Utility class to handle optimistic locking failures with exponential backoff retry strategy.
 * This replaces the need for atomic database operations by leveraging JPA's @Version mechanism.
 */
@Component
@Slf4j
public class BalanceTransactionRetryUtil {

    private static final int MAX_RETRIES = 5;
    private static final long INITIAL_BACKOFF_MS = 50;

    /**
     * Executes a balance operation with automatic retry on optimistic lock failures.
     * Uses exponential backoff: 50ms, 100ms, 200ms, 400ms, 800ms
     *
     * @param operation Name of the operation for logging
     * @param action The operation to execute
     * @param <T> Return type of the operation
     * @return Result of the operation
     * @throws RuntimeException if all retries are exhausted
     */
    public <T> T executeWithRetry(String operation, Supplier<T> action) {
        int attempt = 0;
        
        while (attempt < MAX_RETRIES) {
            try {
                T result = action.get();
                
                if (attempt > 0) {
                    log.info("[{}] Succeeded after {} retry attempts", operation, attempt);
                }
                
                return result;
                
            } catch (OptimisticLockException | 
                     ObjectOptimisticLockingFailureException | 
                     StaleObjectStateException e) {
                
                attempt++;
                
                if (attempt >= MAX_RETRIES) {
                    log.error("[{}] Failed after {} retries due to optimistic lock conflict", 
                            operation, MAX_RETRIES);
                    throw new RuntimeException(
                        "Balance operation '" + operation + "' failed due to concurrent modification after " + 
                        MAX_RETRIES + " retries. Please try again.", e);
                }
                
                long backoffMs = INITIAL_BACKOFF_MS * (1L << attempt); // Exponential: 100, 200, 400, 800, 1600ms
                log.warn("[{}] Optimistic lock conflict detected, retrying... (attempt {}/{}, backoff={}ms)", 
                        operation, attempt, MAX_RETRIES, backoffMs);
                
                try {
                    Thread.sleep(backoffMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    log.error("[{}] Retry interrupted", operation);
                    throw new RuntimeException("Balance operation retry interrupted", ie);
                }
            }
        }
        
        throw new RuntimeException("Unexpected error in retry logic for operation: " + operation);
    }

    /**
     * Executes a void balance operation with automatic retry on optimistic lock failures.
     *
     * @param operation Name of the operation for logging
     * @param action The operation to execute
     */
    public void executeWithRetryVoid(String operation, Runnable action) {
        executeWithRetry(operation, () -> {
            action.run();
            return null;
        });
    }
}
