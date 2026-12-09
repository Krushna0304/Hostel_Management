package com.krunity.HostelManagment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RoomAllocationRequest {

    @NotBlank(message = "AgreementId is required")
    private String agreementId;

    @NotNull(message = "TenantId is required")
    private UUID tenantId;
}
