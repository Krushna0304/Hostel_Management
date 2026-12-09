package com.krunity.HostelManagment.dto;


import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public  class RecordOtherChargeCashPaymentRequest {
    @NotNull
    private UUID chargeId;

    @NotNull
    private UUID tenantId;

    @NotNull
    @Positive
    private java.math.BigDecimal amount;

    // Retained for older clients but never trusted; ownership comes from the session.
    private UUID ownerId;

    private String notes;
}