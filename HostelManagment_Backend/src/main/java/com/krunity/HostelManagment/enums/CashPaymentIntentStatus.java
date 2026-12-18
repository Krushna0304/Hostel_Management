package com.krunity.HostelManagment.enums;

/**
 * Lifecycle of a cash-payment authorization. A payment can only be posted after
 * its recipient has confirmed the cash handover with the OTP.
 */
public enum CashPaymentIntentStatus {
    OTP_ISSUED,
    CONFIRMED,
    POSTED,
    EXPIRED,
    VOID
}
