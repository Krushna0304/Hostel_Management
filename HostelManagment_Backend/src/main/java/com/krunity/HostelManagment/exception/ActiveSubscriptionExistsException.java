package com.krunity.HostelManagment.exception;

/**
 * Thrown when an owner already has an active subscription
 * and an operation requiring no active subscription is attempted
 */
public class ActiveSubscriptionExistsException extends RuntimeException {
    public ActiveSubscriptionExistsException(String message) {
        super(message);
    }
}
