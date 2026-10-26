package com.krunity.HostelManagment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Data
@Getter
@Setter
public class VerifySubscriptionPaymentRequest {

    @NotBlank(message = "Order ID is required")
    private String orderId;

    @NotBlank(message = "Payment ID is required")
    private String paymentId;

    @NotBlank(message = "Payment signature is required")
    private String signature;

    @NotNull(message = "Subscription plan version ID is required")
    private UUID versionId;

    @NotBlank(message = "Billing cycle is required")
    @Pattern(
            regexp = "^(MONTHLY|QUARTERLY|ANNUAL)$",
            message = "Billing cycle must be MONTHLY, QUARTERLY, or ANNUAL"
    )
    private String billingCycle;
}
