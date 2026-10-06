package com.krunity.HostelManagment.exception;

/**
 * Thrown when owner attempts to purchase a duplicate plan
 * (same plan or equivalent tier)
 */
public class DuplicateSubscriptionException extends RuntimeException {
    public DuplicateSubscriptionException(String message) {
        super(message);
    }
}
