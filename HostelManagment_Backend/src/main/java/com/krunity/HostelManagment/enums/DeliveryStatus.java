package com.krunity.HostelManagment.enums;


// ─── Enums ────────────────────────────────────────────────────────────────

public enum DeliveryStatus {
    PENDING,    // Notification scheduled but not yet sent
    SENT,       // Notification sent to delivery service
    DELIVERED,  // Notification successfully delivered
    FAILED,     // Notification delivery failed
    CANCELLED   // Notification cancelled (e.g., tenant took action)
}