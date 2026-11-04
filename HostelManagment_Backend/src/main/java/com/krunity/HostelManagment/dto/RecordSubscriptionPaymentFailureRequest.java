package com.krunity.HostelManagment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RecordSubscriptionPaymentFailureRequest {

    @NotBlank(message = "Order ID is required")
    private String orderId;

    @Size(max = 1000, message = "Failure reason must not exceed 1000 characters")
    private String reason;

    @Size(max = 100, message = "Payment ID must not exceed 100 characters")
    private String paymentId;
}
