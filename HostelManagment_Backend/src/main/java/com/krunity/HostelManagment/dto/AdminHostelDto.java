package com.krunity.HostelManagment.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
public class AdminHostelDto {

    // ─── HOSTEL BASIC INFO ──────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HostelSummary {
        private UUID hostelId;
        private String hostelName;
        private String hostelAddress;
        private UUID ownerId;
        private String ownerName;
        private String status;              // ACTIVE, SUSPENDED, PENDING_APPROVAL
        private Integer totalRooms;
        private Integer occupiedRooms;
        private Integer totalBeds;
        private Integer occupiedBeds;
        private Double occupancyRate;
        private Integer activeTenants;
        private LocalDateTime createdAt;
        private LocalDateTime suspendedAt;
        private String suspensionReason;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HostelDetail {
        private UUID hostelId;
        private String hostelName;
        private String hostelAddress;
        private UUID ownerId;
        private String ownerName;
        private String ownerPhoneNumber;
        private String status;              // ACTIVE, SUSPENDED, PENDING_APPROVAL
        private LocalDateTime createdAt;
        
        // Statistics
        private Integer totalRooms;
        private Integer occupiedRooms;
        private Integer availableRooms;
        private Integer totalBeds;
        private Integer occupiedBeds;
        private Integer availableBeds;
        private Double occupancyRate;
        
        // Tenant & Agreement Info
        private Integer activeTenants;
        private Integer activeAgreements;
        private Integer totalAgreements;
        
        // Suspension/Approval Info
        private boolean isSuspended;
        private LocalDateTime suspendedAt;
        private String suspensionReason;
        private String suspendedBy;
        private LocalDateTime approvedAt;
        private String approvedBy;
        
        // Nested details
        private List<RoomInfo> rooms;
        private List<TenantInfo> tenants;
        private List<AgreementSummaryInfo> agreements;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RoomInfo {
        private UUID roomId;
        private String roomNumber;
        private Integer floor;
        private String roomType;
        private Integer totalBeds;
        private Integer occupiedBeds;
        private Integer availableBeds;
        private Boolean isActive;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TenantInfo {
        private UUID tenantId;
        private String tenantName;
        private String phoneNumber;
        private String roomNumber;
        private LocalDateTime checkInDate;
        private LocalDateTime expectedCheckOutDate;
        private String status;              // ACTIVE, PENDING_SETTLEMENT
        private Double pendingAmount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AgreementSummaryInfo {
        private String agreementId;   // MongoDB ObjectId string (24-char hex)
        private UUID tenantId;
        private String tenantName;
        private String roomNumber;
        private String status;              // PENDING, APPROVED, SETTLED
        private LocalDateTime startDate;
        private LocalDateTime endDate;
        private Double monthlyRent;
    }

    // ─── PAGINATION ─────────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HostelListResponse {
        private List<HostelSummary> hostels;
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
    public static class HostelFilter {
        private String search;              // Search by name, address, owner name
        private String status;              // ACTIVE, SUSPENDED, PENDING_APPROVAL
        private UUID ownerId;               // Filter by owner
        private Integer pageNumber;
        private Integer pageSize;
        private String sortBy;              // created_at, hostel_name, occupancy_rate
        private String sortDirection;       // ASC, DESC
    }

    // ─── ACTIONS ────────────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ApproveRequest {
        private UUID hostelId;
        private String reason;              // Optional approval reason/notes
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SuspendRequest {
        private UUID hostelId;
        private String reason;              // Suspension reason (required)
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReactivateRequest {
        private UUID hostelId;
        private String reason;              // Reactivation reason
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActionResponse {
        private boolean success;
        private String message;
        private LocalDateTime timestamp;
        private UUID hostelId;
        private String newStatus;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HealthResponse {
        private boolean success;
        private String status;
        private String module;
        private LocalDateTime timestamp;
    }

    // ─── OCCUPANCY INFO ─────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OccupancyInfo {
        private Integer totalRooms;
        private Integer occupiedRooms;
        private Integer availableRooms;
        private Integer totalBeds;
        private Integer occupiedBeds;
        private Integer availableBeds;
        private Double roomOccupancyRate;
        private Double bedOccupancyRate;
    }
}
