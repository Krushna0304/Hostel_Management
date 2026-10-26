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
public class CreateSubscriptionPaymentOrderRequest {

    @NotNull(message = "Subscription plan version ID is required")
    private UUID versionId;

    @NotBlank(message = "Billing cycle is required")
    @Pattern(
            regexp = "^(MONTHLY|QUARTERLY|ANNUAL)$",
            message = "Billing cycle must be MONTHLY, QUARTERLY, or ANNUAL"
    )
    private String billingCycle;

    private String couponCode;
}
