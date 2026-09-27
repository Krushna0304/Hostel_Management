package com.krunity.HostelManagment.dto;

import com.krunity.HostelManagment.enums.SubscriptionTier;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
public class AdminOwnerDto {

    // ─── OWNER BASIC INFO ───────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OwnerSummary {
        private UUID userId;
        private String displayName;
        private String username;
        private String phoneNumber;
        private boolean isActive;
        private LocalDateTime createdAt;
        private LocalDateTime suspendedAt;
        private String suspensionReason;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OwnerDetail {
        private UUID userId;
        private String displayName;
        private String username;
        private String phoneNumber;
        private boolean isActive;
        private LocalDateTime createdAt;
        
        // Subscription Info
        private SubscriptionTier subscriptionTier;
        private LocalDateTime subscriptionStartDate;
        private LocalDateTime subscriptionEndDate;
        private Boolean subscriptionActive;
        
        // Statistics
        private Long totalHostels;
        private Long totalRooms;
        private Long totalTenants;
        private Long totalAgreements;
        private Long totalPayments;
        private Long totalRevenue;
        
        // Status
        private boolean suspended;
        private LocalDateTime suspendedAt;
        private String suspensionReason;
        private String suspendedBy;
    }

    // ─── PAGINATION ─────────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OwnerListResponse {
        private List<OwnerSummary> owners;
        private Integer totalElements;
        private Integer totalPages;
        private Integer currentPage;
        private Integer pageSize;
    }

    // ─── FILTERS ────────────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OwnerFilter {
        private String search;           // Search by name, username, phone
        private String status;           // ACTIVE, SUSPENDED, PENDING_VERIFICATION
        private SubscriptionTier tier;   // Filter by subscription tier
        private Integer pageNumber;
        private Integer pageSize;
        private String sortBy;           // created_at, name, subscription_tier
        private String sortDirection;    // ASC, DESC
    }

    // ─── ACTIONS ────────────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SuspendRequest {
        private UUID ownerId;
        private String reason;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReactivateRequest {
        private UUID ownerId;
        private String reason;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActionResponse {
        private boolean success;
        private String message;
        private LocalDateTime timestamp;
    }
}
