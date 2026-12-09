package com.krunity.HostelManagment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public  class CreateOrderApiRequest {
    @NotBlank(message = "agreementId is required")
    private String agreementId;

    /** Kept for backward-compatible clients; the server calculates the actual payable amount. */
    @NotNull
    @Positive(message = "amount must be positive")
    private Long amount;

    @NotBlank(message = "activationToken is required")
    private String activationToken;

    private String currency = "INR";
}