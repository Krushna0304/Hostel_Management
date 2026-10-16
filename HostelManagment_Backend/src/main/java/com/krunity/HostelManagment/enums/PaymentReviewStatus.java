package com.krunity.HostelManagment.enums;

/** Administrative review state only; it never changes the underlying payment status. */
public enum PaymentReviewStatus {
    OPEN,
    RECONCILED,
    EXCEPTION,
    IGNORED
}
