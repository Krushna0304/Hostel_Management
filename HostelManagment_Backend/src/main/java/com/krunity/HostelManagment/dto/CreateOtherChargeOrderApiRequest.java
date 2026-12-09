package com.krunity.HostelManagment.dto;


import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

// Request DTOs for Other Charges
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateOtherChargeOrderApiRequest {
    @NotNull
    private UUID chargeId;

    @NotNull
    @Positive
    private Long amount;

    @NotBlank
    private String currency;

    @NotNull
    private UUID tenantId;
}
