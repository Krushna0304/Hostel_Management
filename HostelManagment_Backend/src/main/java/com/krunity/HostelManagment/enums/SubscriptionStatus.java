package com.krunity.HostelManagment.enums;

public enum SubscriptionStatus {
    PENDING_PAYMENT,
    TRIAL,           // Active trial period
    ACTIVE,          // Paid subscription, active
    EXPIRING,        // Will expire soon (30 days before)
    GRACE_PERIOD,    // After expiry, before suspension (default 7 days)
    EXPIRED,         // Trial ended without payment
    CANCELLED,       // Owner cancelled
    SUSPENDED     // Admin or system suspended (after grace period)
}
