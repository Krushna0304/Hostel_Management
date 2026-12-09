package com.krunity.HostelManagment.enums;

public enum NotificationOutboxStatus {
    PENDING,
    PROCESSING,
    /** The provider accepted the request; this is not a delivery confirmation. */
    SUBMITTED,
    DELIVERED,
    FAILED,
    CANCELLED
}
