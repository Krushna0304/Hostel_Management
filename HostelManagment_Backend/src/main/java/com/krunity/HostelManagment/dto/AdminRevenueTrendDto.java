package com.krunity.HostelManagment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class AdminRevenueTrendDto {

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class RevenueTrendResponse {
        private PeriodInfo currentPeriod;
        private PeriodInfo comparisonPeriod;
        private RevenueTrendKpi kpi;
        private List<RevenueTrendDataPoint> currentSeries;
        private List<RevenueTrendDataPoint> comparisonSeries;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PeriodInfo {
        private LocalDate from;
        private LocalDate to;
        private String label;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class RevenueTrendKpi {
        private BigDecimal totalGross;
        private BigDecimal totalRefunds;
        private BigDecimal totalNet;
        private Long txCount;
        private BigDecimal absoluteChange;
        private BigDecimal growthPct;
        private String bestPeriodLabel;
        private BigDecimal bestPeriodAmount;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class RevenueTrendDataPoint {
        private String label;
        private LocalDate periodStart;
        private BigDecimal gross;
        private BigDecimal refunds;
        private BigDecimal net;
        private Long txCount;
    }
}
