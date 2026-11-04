package com.krunity.HostelManagment.dto;

import lombok.*;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Owner Subscription DTOs
 * Used by owners to view their subscription details, usage, and billing
 */
public class OwnerSubscriptionDto {

    /**
     * Current subscription view
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CurrentSubscription implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private UUID subscriptionId;
        private UUID ownerId;
        private String ownerName;
        private String ownerEmail;

        // Plan information
        private PlanInfo plan;

        // Subscription status
        private String status; // ACTIVE, TRIAL, GRACE_PERIOD, SUSPENDED, CANCELED, EXPIRED
        private String billingCycle; // MONTHLY, ANNUAL
        private Boolean autoRenew;

        // Dates
        private LocalDate currentBillingPeriodStart;
        private LocalDate currentBillingPeriodEnd;
        private LocalDate nextRenewalDate;
        /** Null for free subscriptions; present for paid subscriptions eligible for recurring billing. */
        private LocalDateTime endDate;
        private LocalDateTime trialStartedAt;
        private LocalDateTime trialEndsAt;
        private LocalDateTime gracePeriodEndsAt;
        private LocalDateTime suspendedAt;

        // Pricing
        private BigDecimal monthlyPrice;
        private BigDecimal quarterlyPrice;
        private BigDecimal annualPrice;
        private BigDecimal amountPaid;
        private BigDecimal amountDue;

        // Created/Updated
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    /**
     * Plan information
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlanInfo implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private UUID planId;
        private UUID versionId;
        private String planName;
        private String planSlug;
        private String description;
        private BigDecimal priceMonthly;
        private BigDecimal priceQuarterly;
        private BigDecimal priceAnnually;
        private Integer trialDays;
        private Integer gracePeriodDays;

        // Features
        private List<FeatureInfo> features;
    }

    /**
     * Feature information
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FeatureInfo implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private UUID featureId;
        private String featureCode;
        private String featureName;
        private String featureDescription;
        private Boolean isIncluded;
        private Long limitValue;
    }

    /**
     * Usage information
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UsageInfo implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private Integer hostelCount;
        private Integer userCount;
        private Integer roomCount;
        private Integer tenantCount;
        private Integer staffCount;
        private Integer bookingCount;
        private Long storageUsedMb;
        private Long apiCallsUsed;

        // Percentage usage
        private Integer hostelUsagePercent;
        private Integer userUsagePercent;
        private Integer roomUsagePercent;
        private Integer tenantUsagePercent;
        private Integer staffUsagePercent;
        private Integer bookingUsagePercent;
        private Integer storageUsagePercent;
        private Integer apiUsagePercent;
    }

    /**
     * Payment history item
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PaymentHistoryItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private UUID paymentId;
        private BigDecimal amount;
        private String paymentStatus; // PENDING, COMPLETED, FAILED, REFUNDED
        private String paymentMethod;
        private LocalDateTime paymentDate;
        private LocalDate dueDate;
        private String billingCycle;
        private String transactionId;
        private String failureReason;
        private LocalDateTime createdAt;
    }

    /**
     * Invoice item
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InvoiceItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private UUID invoiceId;
        private String invoiceNumber;
        private BigDecimal totalAmount;
        private BigDecimal taxAmount;
        private BigDecimal discountAmount;
        private String invoiceStatus; // GENERATED, SENT, PAID, OVERDUE, CANCELLED
        private LocalDate billingPeriodStart;
        private LocalDate billingPeriodEnd;
        private LocalDate dueDate;
        private LocalDateTime issuedDate;
        private LocalDateTime sentDate;
        private LocalDateTime paidDate;
        private String invoiceUrl;
        private String notes;
        private LocalDateTime createdAt;
    }

    /**
     * Subscription summary with key info
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SubscriptionSummary implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private UUID subscriptionId;
        private String status;
        private String planName;
        private LocalDate nextRenewalDate;
        private Boolean autoRenew;
        private BigDecimal monthlyPrice;
        private String billingCycle;
        private List<AvailablePlanInfo> availablePlans;
        private Boolean canUpgrade;
        private Boolean canDowngrade;
        private String message; // Status message for UI display
    }

    /**
     * Available plan for upgrade/downgrade
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AvailablePlanInfo implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private UUID planId;
        private String planName;
        private BigDecimal priceMonthly;
        private BigDecimal priceAnnually;
        private Integer maxHostels;
        private String description;
        private Boolean isCurrentPlan;
        private String priceChangeMessage; // E.g., "$10 more per month"
    }

    /**
     * Renewal request
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RenewalRequest implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private UUID subscriptionId;
        private String billingCycle; // MONTHLY, QUARTERLY, or ANNUAL
        private Boolean autoRenew;
    }

    /**
     * Upgrade/Downgrade request
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChangePlanRequest implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private UUID subscriptionId;
        private UUID newPlanId;
        private String effectiveFrom; // IMMEDIATE or NEXT_BILLING_CYCLE
    }

    /**
     * Action response
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActionResponse implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private Boolean success;
        private String message;
        private LocalDateTime timestamp;
    }

    /**
     * Feature usage response - shows current usage vs limit for each feature
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FeatureUsageResponse implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private UUID subscriptionId;
        private String planName;
        private String status;
        private List<FeatureUsageDetail> features;
        private LocalDateTime lastUpdated;
    }

    /**
     * Feature usage detail - individual feature usage tracking
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FeatureUsageDetail implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private String featureCode;
        private String featureName;
        private Long currentUsage;
        private Long limitValue;
        private Double percentageUsed;
        private String usageStatus; // AVAILABLE, APPROACHING_LIMIT, LIMIT_EXCEEDED
        private Boolean isIncluded;
        private LocalDateTime lastUpdated;
    }
}
