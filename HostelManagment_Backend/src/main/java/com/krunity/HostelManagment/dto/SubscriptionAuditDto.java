package com.krunity.HostelManagment.dto;

import lombok.*;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Subscription Audit Trail DTOs
 * Audit history queries and display
 */
public class SubscriptionAuditDto {

    /**
     * Audit Event DTO - single audit trail entry
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AuditEventDto implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private UUID auditId;
        private UUID subscriptionId;
        private UUID ownerId;
        private String ownerName;
        private String transitionType;
        private String fromPlanName;
        private String toPlanName;
        private BigDecimal fromPrice;
        private BigDecimal toPrice;
        private BigDecimal proratedAmount;
        private String reason;
        private String actor;
        private LocalDateTime timestamp;
    }

    /**
     * Audit Trail Response - paginated list
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AuditTrailResponse implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private List<AuditEventDto> events;
        private int totalElements;
        private int totalPages;
        private int currentPage;
        private int pageSize;
        private boolean hasNextPage;
        private boolean hasPreviousPage;
    }

    /**
     * Audit Summary - overview of transitions
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AuditSummary implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private UUID subscriptionId;
        private int totalTransitions;
        private int upgrades;
        private int downgrades;
        private int customizations;
        private int cancellations;
        private LocalDateTime firstEventAt;
        private LocalDateTime lastEventAt;
    }

    /**
     * Transition History - all transitions for a subscription
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TransitionHistoryDto implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private UUID subscriptionId;
        private UUID ownerId;
        private String ownerName;
        private List<AuditEventDto> transitions;
        private LocalDateTime retrievedAt;
    }
}
