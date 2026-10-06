package com.krunity.HostelManagment.enums;

public enum SubscriptionEventType {
    ACTIVATED,              // Subscription activated
    RENEWED,                // Auto-renewal succeeded
    UPGRADED,               // Upgraded to higher plan
    DOWNGRADED,             // Downgraded to lower plan
    CANCELLED,              // Cancellation requested
    SUSPENSION_INITIATED,   // Suspension started
    SUSPENDED,              // Suspended (after grace period)
    RESUMED,                // Resumed from suspension
    EXPIRED,                // Trial or grace period expired
    TRIAL_STARTED,          // Trial period started
    TRIAL_ENDED,            // Trial period ended
    GRACE_PERIOD_STARTED,   // Grace period started
    GRACE_PERIOD_ENDED      // Grace period ended
}
