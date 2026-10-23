package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.AdminRevenueTrendDto.*;
import com.krunity.HostelManagment.repository.SubscriptionPaymentRepository;
import com.krunity.HostelManagment.repository.projection.RevenueTrendProjection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.IsoFields;
import java.util.*;

@Service
@Slf4j
public class AdminRevenueTrendService {

    private final SubscriptionPaymentRepository paymentRepository;


    public AdminRevenueTrendService(SubscriptionPaymentRepository paymentRepository) {
        this.paymentRepository = paymentRepository;
    }

    public RevenueTrendResponse getRevenueTrend(
            LocalDate from, LocalDate to, String groupBy, String comparisonType) {

        if (from == null || to == null) throw new IllegalArgumentException("from and to are required");
        if (from.isAfter(to)) throw new IllegalArgumentException("from must be before or equal to to");
        if ("DAILY".equals(groupBy) && ChronoUnit.DAYS.between(from, to) > 366)
            throw new IllegalArgumentException("Daily grouping supports at most 366 days");

        List<RevenueTrendProjection> currentRaw = queryByGroupBy(groupBy, from, to);
        List<RevenueTrendDataPoint> currentSeries = buildSeries(currentRaw, from, to, groupBy);
        RevenueTrendKpi.RevenueTrendKpiBuilder kpiBuilder = buildKpiFromSeries(currentSeries);

        PeriodInfo compPeriodInfo = null;
        List<RevenueTrendDataPoint> compSeries = Collections.emptyList();
        if (!"NONE".equals(comparisonType)) {
            long daySpan = ChronoUnit.DAYS.between(from, to);
            LocalDate compFrom, compTo;
            if ("SAME_PERIOD_LAST_YEAR".equals(comparisonType)) {
                compFrom = from.minusYears(1);
                compTo = to.minusYears(1);
            } else {
                compFrom = from.minusDays(daySpan + 1);
                compTo = to.minusDays(daySpan + 1);
            }
            List<RevenueTrendProjection> compRaw = queryByGroupBy(groupBy, compFrom, compTo);
            compSeries = buildSeries(compRaw, compFrom, compTo, groupBy);

            compPeriodInfo = PeriodInfo.builder()
                    .from(compFrom).to(compTo)
                    .label(formatPeriodLabel(compFrom, compTo))
                    .build();

            BigDecimal compNet = compSeries.stream()
                    .map(RevenueTrendDataPoint::getNet)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal curNet = currentSeries.stream()
                    .map(RevenueTrendDataPoint::getNet)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal absChange = curNet.subtract(compNet);
            kpiBuilder.absoluteChange(absChange);
            if (compNet.compareTo(BigDecimal.ZERO) != 0) {
                BigDecimal growthPct = absChange
                        .divide(compNet, 4, RoundingMode.HALF_UP)
                        .multiply(BigDecimal.valueOf(100))
                        .setScale(2, RoundingMode.HALF_UP);
                kpiBuilder.growthPct(growthPct);
            }
        }

        PeriodInfo currentPeriodInfo = PeriodInfo.builder()
                .from(from).to(to)
                .label(formatPeriodLabel(from, to))
                .build();

        return RevenueTrendResponse.builder()
                .currentPeriod(currentPeriodInfo)
                .comparisonPeriod(compPeriodInfo)
                .kpi(kpiBuilder.build())
                .currentSeries(currentSeries)
                .comparisonSeries(compSeries)
                .build();
    }

    private List<RevenueTrendProjection> queryByGroupBy(String groupBy, LocalDate from, LocalDate to) {
        return switch (groupBy) {
            case "WEEKLY" -> paymentRepository.findRevenueTrendWeekly(from, to);
            case "MONTHLY" -> paymentRepository.findRevenueTrendMonthly(from, to);
            default -> paymentRepository.findRevenueTrendDaily(from, to);
        };
    }

    private List<RevenueTrendDataPoint> buildSeries(
            List<RevenueTrendProjection> rawData, LocalDate from, LocalDate to, String groupBy) {

        Map<LocalDate, RevenueTrendProjection> byDate = new LinkedHashMap<>();
        for (RevenueTrendProjection p : rawData) {
            if (p.getPeriodStart() != null) byDate.put(p.getPeriodStart(), p);
        }

        List<RevenueTrendDataPoint> series = new ArrayList<>();
        LocalDate cursor = alignCursorToGroupBy(from, groupBy);
        while (!cursor.isAfter(to)) {
            RevenueTrendProjection p = byDate.get(cursor);
            BigDecimal gross = p != null && p.getGross() != null ? p.getGross() : BigDecimal.ZERO;
            BigDecimal refunds = p != null && p.getRefunds() != null ? p.getRefunds() : BigDecimal.ZERO;
            BigDecimal net = gross.subtract(refunds);
            Long txCount = p != null && p.getTxCount() != null ? p.getTxCount() : 0L;
            series.add(RevenueTrendDataPoint.builder()
                    .label(formatBucketLabel(cursor, groupBy))
                    .periodStart(cursor)
                    .gross(gross.setScale(2, RoundingMode.HALF_UP))
                    .refunds(refunds.setScale(2, RoundingMode.HALF_UP))
                    .net(net.setScale(2, RoundingMode.HALF_UP))
                    .txCount(txCount)
                    .build());
            cursor = advanceCursor(cursor, groupBy);
        }
        return series;
    }

    private LocalDate alignCursorToGroupBy(LocalDate from, String groupBy) {
        return switch (groupBy) {
            case "WEEKLY" -> from.with(java.time.DayOfWeek.MONDAY).isAfter(from)
                    ? from.with(java.time.DayOfWeek.MONDAY).minusWeeks(1)
                    : from.with(java.time.DayOfWeek.MONDAY);
            case "MONTHLY" -> from.withDayOfMonth(1);
            default -> from;
        };
    }

    private LocalDate advanceCursor(LocalDate date, String groupBy) {
        return switch (groupBy) {
            case "WEEKLY" -> date.plusWeeks(1);
            case "MONTHLY" -> date.plusMonths(1).withDayOfMonth(1);
            default -> date.plusDays(1);
        };
    }

    private String formatBucketLabel(LocalDate date, String groupBy) {
        return switch (groupBy) {
            case "WEEKLY" -> "W" + date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) + " " + date.getYear();
            case "MONTHLY" -> date.format(DateTimeFormatter.ofPattern("MMM yyyy"));
            default -> date.format(DateTimeFormatter.ofPattern("dd MMM"));
        };
    }

    private String formatPeriodLabel(LocalDate from, LocalDate to) {
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd MMM yyyy");
        return from.format(fmt) + " \u2013 " + to.format(fmt);
    }

    private RevenueTrendKpi.RevenueTrendKpiBuilder buildKpiFromSeries(List<RevenueTrendDataPoint> series) {
        BigDecimal totalGross = BigDecimal.ZERO;
        BigDecimal totalRefunds = BigDecimal.ZERO;
        long totalTx = 0;
        RevenueTrendDataPoint bestPoint = null;

        for (RevenueTrendDataPoint pt : series) {
            totalGross = totalGross.add(pt.getGross());
            totalRefunds = totalRefunds.add(pt.getRefunds());
            totalTx += pt.getTxCount();
            if (bestPoint == null || pt.getNet().compareTo(bestPoint.getNet()) > 0) {
                bestPoint = pt;
            }
        }
        BigDecimal totalNet = totalGross.subtract(totalRefunds);

        return RevenueTrendKpi.builder()
                .totalGross(totalGross.setScale(2, RoundingMode.HALF_UP))
                .totalRefunds(totalRefunds.setScale(2, RoundingMode.HALF_UP))
                .totalNet(totalNet.setScale(2, RoundingMode.HALF_UP))
                .txCount(totalTx)
                .bestPeriodLabel(bestPoint != null ? bestPoint.getLabel() : null)
                .bestPeriodAmount(bestPoint != null ? bestPoint.getNet() : null);
    }
}
