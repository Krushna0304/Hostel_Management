package com.krunity.HostelManagment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Compact, owner-scoped read model for the overview dashboard. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OwnerDashboardDto {
    private String ownerName;
    private Instant generatedAt;
    private DateRange period;
    private List<HostelOption> hostels;
    private Summary summary;
    private CollectionPerformance collectionPerformance;
    private List<TrendPoint> collectionTrend;
    private List<PaymentMethodPoint> collectionByPaymentMethod;
    private List<DashboardAlert> alerts;
    private List<RecentPayment> recentPayments;

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class DateRange {
        private LocalDate from;
        private LocalDate to;
        private LocalDate previousFrom;
        private LocalDate previousTo;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class HostelOption {
        private UUID hostelId;
        private String hostelName;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class Summary {
        private MoneyMetric totalCollected;
        private long outstandingDues;
        private long overdueAmount;
        private long overdueTenantCount;
        private Occupancy occupancy;
        private long activeTenants;
        private long expectedCollectionsNextSevenDays;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class MoneyMetric {
        private long amount;
        private long previousAmount;
        private long absoluteChange;
        /** Null when the comparison baseline is zero. */
        private BigDecimal percentageChange;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class Occupancy {
        private long occupiedBeds;
        private long usableBeds;
        private long availableBeds;
        private BigDecimal rate;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class CollectionPerformance {
        private long obligationsDueInPeriod;
        private long paidTowardPeriodObligations;
        private long remainingForPeriodObligations;
        private long collectionsReceivedInPeriod;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TrendPoint {
        private LocalDate date;
        private long amount;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PaymentMethodPoint {
        private String method;
        private long amount;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class DashboardAlert {
        private String type;
        private String title;
        private String description;
        private String href;
        private String severity;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class RecentPayment {
        private UUID scheduleId;
        private String tenantName;
        private String hostelName;
        private String roomNumber;
        private long amount;
        private String paymentMethod;
        private String status;
        private LocalDateTime paidAt;
    }
}
