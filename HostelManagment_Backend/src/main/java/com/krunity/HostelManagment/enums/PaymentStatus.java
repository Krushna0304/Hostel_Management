package com.krunity.HostelManagment.enums;

public enum PaymentStatus {
    PENDING,    // Awaiting payment
    COMPLETED,  // Payment successful
    FAILED,     // Payment failed
    REFUNDED,    // Payment refunded
    OVERDUE,
    CANCELLED,
    PARTIALLY_PAID
}
