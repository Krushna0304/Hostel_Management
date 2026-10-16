package com.krunity.HostelManagment.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
public class AdminReportDto {

    // ─── DATE RANGE ─────────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DateRange {
        private LocalDate from;
        private LocalDate to;
    }

    // ─── REVENUE REPORT ─────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RevenueReportResponse {
        private String reportType;
        private DateRange dateRange;
        private String groupBy;
        private List<RevenueData> data;
        private RevenueSummary summary;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RevenueData {
        private String period;
        private BigDecimal totalRevenue;
        private BigDecimal collectedRevenue;
        private BigDecimal pendingRevenue;
        private Long transactionCount;
        private BigDecimal avgTransactionValue;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RevenueSummary {
        private BigDecimal totalRevenue;
        private BigDecimal totalCollected;
        private BigDecimal totalPending;
        private Double collectionRate;
    }

    // ─── PAYMENT REPORT ─────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PaymentReportResponse {
        private String reportType;
        private DateRange dateRange;
        private PaymentSummary summary;
        private Map<String, ModeBreakdown> modeBreakdown;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PaymentSummary {
        private Long totalPayments;
        private Long completedPayments;
        private Long failedPayments;
        private Long pendingPayments;
        private BigDecimal totalAmount;
        private BigDecimal completedAmount;
        private BigDecimal failedAmount;
        private BigDecimal pendingAmount;
        private Double successRate;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ModeBreakdown {
        private Long count;
        private BigDecimal amount;
        private Double successRate;
    }

    // ─── COLLECTION REPORT ──────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CollectionReportResponse {
        private String reportType;
        private DateRange dateRange;
        private CollectionSummary summary;
        private List<CollectionByOwner> byOwner;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CollectionSummary {
        private BigDecimal totalDue;
        private BigDecimal collected;
        private BigDecimal pending;
        private BigDecimal overdue;
        private Double collectionRate;
        private Long daysOverdue;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CollectionByOwner {
        private UUID ownerId;
        private String ownerName;
        private BigDecimal totalDue;
        private BigDecimal collected;
        private BigDecimal pending;
        private Double collectionRate;
    }

    // ─── USER REPORT ────────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserReportResponse {
        private String reportType;
        private DateRange dateRange;
        private UserSummary summary;
        private List<MonthlyGrowth> monthlyGrowth;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserSummary {
        private Long totalUsers;
        private Long owners;
        private Long tenants;
        private Long admins;
        private Long newOwnersMonthly;
        private Long newTenantsMonthly;
        private Long activeUsers;
        private Long inactiveUsers;
        private Double activeRate;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MonthlyGrowth {
        private String month;
        private Long owners;
        private Long tenants;
        private Long admins;
    }

    // ─── SETTLEMENT REPORT ──────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SettlementReportResponse {
        private String reportType;
        private DateRange dateRange;
        private SettlementSummary summary;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SettlementSummary {
        private Long totalSettlements;
        private Long pendingSettlements;
        private Long approvedSettlements;
        private Long rejectedSettlements;
        private Long completedSettlements;
        private BigDecimal totalAmount;
        private Double avgResolutionDays;
    }

    // ─── AGREEMENT REPORT ───────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AgreementReportResponse {
        private String reportType;
        private DateRange dateRange;
        private AgreementSummary summary;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AgreementSummary {
        private Long totalAgreements;
        private Long activeAgreements;
        private Long settledAgreements;
        private Long draftAgreements;
        private BigDecimal avgAgreementValue;
        private Long avgTenancyDays;
    }

    // ─── EXPORT REQUEST/RESPONSE ────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExportReportRequest {
        private String reportType;
        private LocalDate dateFrom;
        private LocalDate dateTo;
        private String format;           // CSV, PDF, EXCEL
        private Boolean includeCharts;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExportReportResponse {
        private Boolean success;
        private String downloadUrl;
        private String fileName;
        private String fileSize;
    }
}
