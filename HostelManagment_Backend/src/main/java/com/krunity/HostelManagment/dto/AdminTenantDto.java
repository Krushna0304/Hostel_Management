package com.krunity.HostelManagment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
public class AdminTenantDto {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TenantFilter {
        private String search;
        private String accountStatus;
        private String association;
        private UUID ownerId;
        private Integer pageNumber;
        private Integer pageSize;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TenantSummary {
        private UUID userId;
        private String displayName;
        private String username;
        private String phoneNumber;
        private boolean active;
        private LocalDateTime createdAt;
        private String association;
        private UUID ownerId;
        private String ownerName;
        private UUID hostelId;
        private String hostelName;
        private String roomNumber;
        private String allotmentStatus;
        private LocalDate allotmentStartDate;
        private LocalDate allotmentEndDate;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TenantListResponse {
        private List<TenantSummary> tenants;
        private long totalElements;
        private int totalPages;
        private int currentPage;
        private int pageSize;
        private boolean hasPreviousPage;
        private boolean hasNextPage;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OwnerOption {
        private UUID ownerId;
        private String ownerName;
        private String username;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TenantAccountActivity {
        private UUID auditId;
        private String action;
        private String reason;
        private boolean previousActive;
        private boolean currentActive;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TenantDetail {
        private TenantSummary tenant;
        private List<TenantAccountActivity> accountActivity;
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
