package com.krunity.HostelManagment.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Data;

/** API contracts for authorising and managing a recurring payment mandate. */
public final class AutoRenewDtos {
    private AutoRenewDtos() { }

    @Data
    public static class UpdateRequest {
        @NotNull
        private Boolean enabled;
    }

    @Data
    public static class AuthorizeRequest {
        @NotNull
        private String razorpaySubscriptionId;
        @NotNull
        private String razorpayPaymentId;
        @NotNull
        private String razorpaySignature;
    }

    @Data
    @Builder
    public static class CheckoutResponse {
        private String subscriptionId;
        private String providerKey;
        private String planName;
        private String billingCycle;
    }

    /** Result returned only after the provider mandate has been cancelled or was already terminal. */
    @Data
    @Builder
    public static class DisableResponse {
        private String providerSubscriptionId;
        private String providerStatus;
        private boolean mandateCancelled;
        private boolean alreadyDisabled;
    }
}
