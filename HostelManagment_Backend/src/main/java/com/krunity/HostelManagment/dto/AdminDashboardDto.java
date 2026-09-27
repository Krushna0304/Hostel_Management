package com.krunity.HostelManagment.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminDashboardDto {

    // ─── KPI CARDS ─────────────────────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KpiCard {
        private String title;
        private Long value;
        private String description;
        private String trend;  // UP, DOWN, NEUTRAL
        private Double percentage;  // trend percentage
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MetricsSnapshot {
        private Long totalOwners;
        private Long activeOwners;
        private Long totalHostels;
        private Long totalRooms;
        private Long occupiedRooms;
        private Double occupancyRate;
        private Long totalTenants;
        private Long activeTenants;
        private Long activeUsers;
        private Long activeSubscriptions;
        private Long expiringSubscriptions;
        private BigDecimal monthlySubscriptionRevenue;
        private Long openSupportTickets;
    }

    // ─── OPERATIONAL ALERTS ────────────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Alert {
        private String id;
        private String type;  // PENDING_OWNER_VERIFICATION, PENDING_HOSTEL_APPROVAL, etc.
        private String title;
        private String message;
        private String severity;  // HIGH, MEDIUM, LOW
        private LocalDateTime createdAt;
        private String actionUrl;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AlertsSummary {
        private Long pendingOwnerVerifications;
        private Long pendingHostelApprovals;
        private Long expiringSubscriptionsCount;
        private Long expiredSubscriptionsCount;
        private Long failedPayments;
        private Long openSupportTickets;
        private List<Alert> recentAlerts;
    }

    // ─── RECENT ACTIVITY ───────────────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActivityLog {
        private String id;
        private String type;  // NEW_OWNER, NEW_HOSTEL, SUBSCRIPTION_PURCHASE, etc.
        private String title;
        private String description;
        private LocalDateTime timestamp;
        private String relatedEntity;
        private String relatedEntityId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecentActivitySummary {
        private List<ActivityLog> activities;
        private Integer totalActivities;
    }

    // ─── CHART DATA ────────────────────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GrowthPoint {
        private String date;
        private Long value;
        private Long cumulative;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GrowthChart {
        private String title;
        private String metric;
        private List<GrowthPoint> data;
        private Long currentValue;
        private Double growthPercentage;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RevenueDataPoint {
        private String period;  // "2024-01", "2024-02", etc. or "Monday", "Tuesday"
        private BigDecimal revenue;
        private Long transactionCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RevenueChart {
        private String title;
        private String interval;  // "daily", "weekly", "monthly"
        private List<RevenueDataPoint> data;
        private BigDecimal totalRevenue;
        private Long totalTransactions;
        private Double successRate;
    }

    // ─── COMPLETE DASHBOARD RESPONSE ───────────────────────────────────────

    private MetricsSnapshot metrics;
    private AlertsSummary alerts;
    private RecentActivitySummary recentActivity;
    private List<GrowthChart> growthCharts;
    private RevenueChart revenueChart;
    private LocalDateTime generatedAt;
}
