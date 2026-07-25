package com.telco_ocs.OCS.balanceService.service;

/**
 * Exception thrown when a balance operation cannot be completed due to insufficient funds.
 * This is a business logic exception, not a technical failure.
 */
public class InsufficientBalanceException extends RuntimeException {
    
    public InsufficientBalanceException(String message) {
        super(message);
    }
    
    public InsufficientBalanceException(String message, Throwable cause) {
        super(message, cause);
    }
}
