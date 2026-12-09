package com.krunity.HostelManagment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public  class CreateInstallmentOrderApiRequest {
    @NotBlank(message = "scheduleId is required")
    private String scheduleId;

    @NotNull
    @Positive(message = "amount must be positive")
    private Long amount;

    private String currency = "INR";
}