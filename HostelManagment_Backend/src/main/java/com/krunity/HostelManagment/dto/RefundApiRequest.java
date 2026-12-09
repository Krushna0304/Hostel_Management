package com.krunity.HostelManagment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public  class RefundApiRequest {
    @NotBlank(message = "paymentId is required")
    private String paymentId;

    @NotNull
    @Positive
    private Long amount;

    private String reason;
}
