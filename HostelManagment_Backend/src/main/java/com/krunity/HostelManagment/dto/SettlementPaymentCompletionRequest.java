package com.krunity.HostelManagment.dto;

import com.krunity.HostelManagment.enums.TransactionMode;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** Payment evidence required to complete an approved settlement. */
public record SettlementPaymentCompletionRequest(
        @NotNull(message = "Payment mode is required") TransactionMode paymentMode,
        String paymentReference,
        UUID cashPaymentIntentId,
        String otp) {
}
