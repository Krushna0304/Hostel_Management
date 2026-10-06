package com.krunity.HostelManagment.enums;

public enum InvoiceStatus {
    GENERATED,  // Invoice created
    SENT,       // Sent to owner
    PAID,       // Payment received
    OVERDUE,    // Payment not received by due date
    CANCELLED,   // Invoice cancelled
    DRAFT
}
