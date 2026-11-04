package com.krunity.HostelManagment.dto;

import lombok.*;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.krunity.HostelManagment.dto.CreateOrderResponse;

/**
 * Subscription Transition DTOs
 * Handles upgrade, downgrade, and transition-related requests/responses
 */
public class SubscriptionTransitionDto {

    /**
     * Upgrade Request - owner initiates upgrade to higher tier
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpgradeRequest implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        @NotNull(message = "Target subscription version is required")
        private UUID targetVersionId;
        @Size(max = 500, message = "Reason must not exceed 500 characters")
        private String reason;
    }

    /**
     * Upgrade Response - upgrade result with pro-ration details
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpgradeResponse implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private boolean success;
        private UUID subscriptionId;
        private UUID fromVersionId;
        private UUID toVersionId;
        private String fromPlanName;
        private String toPlanName;
        private BigDecimal chargeAmount;
        private LocalDateTime appliedAt;
        private UUID pendingTransitionId;
        private CreateOrderResponse paymentOrder;
        private String message;
    }

    /** Server-calculated quote shown before an owner opens checkout. */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpgradeQuoteResponse implements Serializable {
        private UUID fromVersionId;
        private UUID toVersionId;
        private String fromPlanName;
        private String toPlanName;
        private String billingCycle;
        private LocalDate billingPeriodStart;
        private LocalDate nextRenewalDate;
        private long periodDays;
        private long remainingDays;
        private BigDecimal currentPlanCredit;
        private BigDecimal newPlanCharge;
        private BigDecimal amountDueNow;
        private BigDecimal nextRenewalAmount;
        private String currency;
    }

    /**
     * Downgrade Request - owner initiates downgrade to lower tier
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DowngradeRequest implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        @NotNull(message = "Target subscription version is required")
        private UUID targetVersionId;
        @Size(max = 500, message = "Reason must not exceed 500 characters")
        private String reason;
        /** REPLACE creates the requested transition alone; COMBINE keeps the other scheduled attribute. */
        private String pendingResolution;
    }

    /**
     * Downgrade Response - scheduled downgrade details
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DowngradeResponse implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private boolean success;
        private UUID pendingTransitionId;
        private UUID fromVersionId;
        private UUID toVersionId;
        private String fromPlanName;
        private String toPlanName;
        private LocalDate scheduledDate;
        private LocalDateTime createdAt;
        private String message;
    }

    /**
     * Pending Transition DTO - view pending subscription changes
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PendingTransitionDto implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private UUID transitionId;
        private String transitionType;
        private UUID fromVersionId;
        private UUID toVersionId;
        private String fromPlanName;
        private String toPlanName;
        private LocalDate scheduledDate;
        private String status;
        private String reason;
        private String fromBillingCycle;
        private String toBillingCycle;
        private BigDecimal chargeAmount;
        private Boolean isConfirmed;
        private LocalDateTime createdAt;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ConfirmPendingTransitionResponse implements Serializable {
        private UUID transitionId;
        private UUID toVersionId;
        private String billingCycle;
        private BigDecimal chargeAmount;
        private CreateOrderResponse paymentOrder;
        private String message;
    }

    /** Request to move the current plan to another available billing frequency. */
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class BillingCycleChangeRequest implements Serializable {
        @NotNull(message = "Billing cycle is required")
        private String targetBillingCycle;
        private String pendingResolution;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class BillingCycleChangeResponse implements Serializable {
        private UUID pendingTransitionId;
        private UUID toVersionId;
        private String fromBillingCycle;
        private String toBillingCycle;
        private LocalDate scheduledDate;
        private BigDecimal chargeAmount;
        private CreateOrderResponse paymentOrder;
        private String message;
    }

    /** Read-only decision model used to render the replacement/combine confirmation cards. */
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TransitionPreviewRequest implements Serializable {
        @NotNull private String requestedType; // DOWNGRADE or BILLING_CYCLE_CHANGE
        private UUID targetVersionId;
        private String targetBillingCycle;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TransitionPreviewResponse implements Serializable {
        private boolean decisionRequired;
        private boolean blockedByPendingPayment;
        private String message;
        private TransitionChoiceDto replace;
        private TransitionChoiceDto combine;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TransitionChoiceDto implements Serializable {
        private String resolution;
        private String planName;
        private UUID versionId;
        private String billingCycle;
        private LocalDate effectiveDate;
        private BigDecimal price;
        private String description;
    }

    /** A plan-version that is eligible for a specific owner transition. */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TransitionOptionDto implements Serializable {
        private UUID versionId;
        private UUID planId;
        private String planName;
        private String description;
        private BigDecimal priceMonthly;
        private BigDecimal priceQuarterly;
        private BigDecimal priceAnnually;
    }

    /**
     * Cancel Pending Transition Request
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CancelPendingRequest implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private String reason;
    }

    /**
     * Cancel Pending Transition Response
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CancelPendingResponse implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private boolean success;
        private UUID transitionId;
        private String message;
        private LocalDateTime cancelledAt;
    }

    /**
     * Proration Details - breakdown of upgrade cost
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProrationType implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private long daysRemaining;
        private BigDecimal currentDailyRate;
        private BigDecimal newDailyRate;
        private BigDecimal chargeAmount;
    }
}
