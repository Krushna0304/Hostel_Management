package com.krunity.HostelManagment.dto;

import java.util.UUID;

/** Response returned when a cash-payment OTP has been issued. */
public record CashPaymentIntentResponse(UUID intentId, String status, String message) {
}
