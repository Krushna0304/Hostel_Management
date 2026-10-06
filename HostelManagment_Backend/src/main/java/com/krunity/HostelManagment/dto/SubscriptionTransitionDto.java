package com.krunity.HostelManagment.dto;

import lombok.*;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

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

        private UUID targetVersionId;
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
        private String message;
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

        private UUID targetVersionId;
        private String reason;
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
        private LocalDateTime createdAt;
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
