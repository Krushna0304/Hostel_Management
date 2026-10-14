package com.krunity.HostelManagment.dto;

import lombok.*;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Subscription Assignment DTOs
 * Admin-driven subscription management
 */
public class SubscriptionAssignmentDto {

    /**
     * Assign Subscription Request - admin assigns plan to owner
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AssignRequest implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private UUID ownerId;
        private UUID versionId;
        private String reason;
    }

    /**
     * Assign Subscription Response
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AssignResponse implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private boolean success;
        private UUID subscriptionId;
        private UUID ownerId;
        private UUID versionId;
        private String planName;
        private String status;
        private BigDecimal pricePaid;
        private LocalDate nextRenewalDate;
        private LocalDateTime createdAt;
        private String message;
    }

    /**
     * Customize Feature Request - override feature limit
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CustomizeFeatureRequest implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private String featureCode;
        private Long limitValue;
    }

    /**
     * Customize Feature Response
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CustomizeFeatureResponse implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private boolean success;
        private UUID subscriptionId;
        private String featureCode;
        private String featureName;
        private Long limitValue;
        private boolean isCustomized;
        private LocalDateTime appliedAt;
        private String message;
    }

    /**
     * Deactivate Subscription Request
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DeactivateRequest implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private String reason;
    }

    /**
     * Deactivate Subscription Response
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DeactivateResponse implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private boolean success;
        private UUID subscriptionId;
        private String status;
        private String reason;
        private LocalDateTime deactivatedAt;
        private String message;
    }

    /**
     * Feature Info for subscription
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
        private String valueType;
        private Long limitValue;
        private boolean isIncluded;
        private boolean isCustomized;
    }

    /**
     * Subscription Details Response - admin view
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SubscriptionDetails implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private UUID subscriptionId;
        private UUID ownerId;
        private String ownerName;
        private String ownerEmail;
        private UUID versionId;
        private String planName;
        private String planSlug;
        private BigDecimal pricePaid;
        private String billingCycle;
        private String status;
        private LocalDate startDate;
        private LocalDate endDate;
        private LocalDate nextRenewalDate;
        private boolean autoRenew;
        private LocalDateTime trialEndsAt;
        private LocalDateTime gracePeriodEndsAt;
        private LocalDateTime suspendedAt;
        private String suspendedReason;
        private LocalDateTime cancellationRequestedAt;
        private String cancellationReason;
        private List<FeatureInfo> features;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    /**
     * Subscription List Response - pagination
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SubscriptionListResponse implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private List<SubscriptionSummary> subscriptions;
        private int totalElements;
        private int totalPages;
        private int currentPage;
        private int pageSize;
        private boolean hasNextPage;
        private boolean hasPreviousPage;
    }

    /**
     * Subscription Summary - list view
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SubscriptionSummary implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private UUID subscriptionId;
        private UUID ownerId;
        private String ownerName;
        private String planName;
        private UUID versionId;
        private String status;
        private BigDecimal pricePaid;
        private String billingCycle;
        private LocalDate startDate;
        private LocalDate endDate;
        private LocalDate nextRenewalDate;
        private boolean autoRenew;
        private String pendingTransitionType;
        private String pendingTargetPlanName;
        private LocalDateTime createdAt;
    }
}
