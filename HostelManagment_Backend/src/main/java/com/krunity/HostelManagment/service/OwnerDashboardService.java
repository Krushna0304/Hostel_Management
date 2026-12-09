package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.OwnerCollectionSummaryResponse;
import com.krunity.HostelManagment.dto.OwnerDashboardDto;
import com.krunity.HostelManagment.enums.RoomAllotmentStatus;
import com.krunity.HostelManagment.enums.TransactionMode;
import com.krunity.HostelManagment.enums.TransactionStatus;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.HostelRepository;
import com.krunity.HostelManagment.repository.PaymentRequestScheduleRepository;
import com.krunity.HostelManagment.repository.RoomAllotmentRepository;
import com.krunity.HostelManagment.repository.RoomRepository;
import com.krunity.HostelManagment.repository.TransactionRepository;
import com.krunity.HostelManagment.util.ApplicationContext;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Read-only analytics service for an owner's property portfolio. Tenant payment
 * schedules are the collection source of truth; platform subscriptions are not
 * consulted here.
 */
@Service
public class OwnerDashboardService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");
    private static final List<TransactionStatus> OPEN_PAYMENT_STATUSES = List.of(
            TransactionStatus.SCHEDULED, TransactionStatus.OVERDUE,
            TransactionStatus.PARTIALLY_PAID, TransactionStatus.PENDING,
            TransactionStatus.FAILED);

    private final HostelRepository hostelRepository;
    private final PaymentRequestScheduleRepository scheduleRepository;
    private final RoomRepository roomRepository;
    private final RoomAllotmentRepository allotmentRepository;
    private final TransactionRepository transactionRepository;
    private final AllotmentService allotmentService;
    private final PaymentScheduleService paymentScheduleService;

    public OwnerDashboardService(
            HostelRepository hostelRepository,
            PaymentRequestScheduleRepository scheduleRepository,
            RoomRepository roomRepository,
            RoomAllotmentRepository allotmentRepository,
            TransactionRepository transactionRepository,
            AllotmentService allotmentService,
            PaymentScheduleService paymentScheduleService) {
        this.hostelRepository = hostelRepository;
        this.scheduleRepository = scheduleRepository;
        this.roomRepository = roomRepository;
        this.allotmentRepository = allotmentRepository;
        this.transactionRepository = transactionRepository;
        this.allotmentService = allotmentService;
        this.paymentScheduleService = paymentScheduleService;
    }

    @Transactional
    public OwnerDashboardDto getSummary(UUID hostelId, LocalDate from, LocalDate to,User owner) {
        if(owner == null){
            owner = ApplicationContext.getUser();
        }
            ApplicationContext.getUser();
        if (owner == null || owner.getUserId() == null) {
            throw new IllegalStateException("An authenticated owner is required");
        }
        validateRange(from, to);
        UUID ownerId = owner.getUserId();
        if (hostelId != null && hostelRepository.findByHostelIdAndOwner_UserId(hostelId, ownerId) == null) {
            throw new NotFoundException("Hostel not found or you do not have access to it");
        }

        LocalDateTime fromStart = from.atStartOfDay();
        LocalDateTime toExclusive = to.plusDays(1).atStartOfDay();
        long days = java.time.temporal.ChronoUnit.DAYS.between(from, to) + 1;
        LocalDate previousFrom = from.minusDays(days);
        LocalDate previousTo = from.minusDays(1);

        long collected = amount(scheduleRepository.sumCompletedPaymentsForOwnerDashboard(
                ownerId, hostelId, fromStart, toExclusive, TransactionStatus.COMPLETED));
        long previousCollected = amount(scheduleRepository.sumCompletedPaymentsForOwnerDashboard(
                ownerId, hostelId, previousFrom.atStartOfDay(), fromStart, TransactionStatus.COMPLETED));

        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        long outstanding = amount(scheduleRepository.sumOutstandingDueForOwnerDashboard(
                ownerId, hostelId, today, OPEN_PAYMENT_STATUSES));
        long overdue = amount(scheduleRepository.sumOverdueForOwnerDashboard(
                ownerId, hostelId, today, OPEN_PAYMENT_STATUSES));
        long overdueTenantCount = amount(scheduleRepository.countOverdueTenantsForOwnerDashboard(
                ownerId, hostelId, today, OPEN_PAYMENT_STATUSES));
        long expected = amount(scheduleRepository.sumExpectedCollectionsForOwnerDashboard(
                ownerId, hostelId, today.plusDays(1), today.plusDays(7), OPEN_PAYMENT_STATUSES));

        long usableBeds = amount(roomRepository.sumUsableBedsForOwnerDashboard(ownerId, hostelId));
        long occupiedBeds = amount(allotmentRepository.countOccupyingBedsForOwnerDashboard(
                ownerId, hostelId, today, RoomAllotmentStatus.occupyingStatuses()));
        long activeTenants = amount(allotmentRepository.countActiveTenantsForOwnerDashboard(
                ownerId, hostelId, today, RoomAllotmentStatus.occupyingStatuses()));
        long availableBeds = Math.max(0, usableBeds - occupiedBeds);

        List<Object[]> performanceRows = scheduleRepository.sumDueAndAppliedForOwnerDashboard(
                ownerId, hostelId, from, to, toExclusive);
        long dueInPeriod = performanceRows.isEmpty() ? 0 : amount(performanceRows.get(0)[0]);
        long paidTowardDueInPeriod = performanceRows.isEmpty() ? 0 : amount(performanceRows.get(0)[1]);

        List<PaymentRequestSchedule> recentSchedules = scheduleRepository
                .findRecentCompletedForOwnerDashboard(ownerId, hostelId, fromStart, toExclusive,
                        TransactionStatus.COMPLETED, PageRequest.of(0, 8))
                .getContent();
        Map<UUID, TransactionMode> modesByTransactionId = paymentModes(recentSchedules);

        return OwnerDashboardDto.builder()
                .ownerName(owner.getDisplayName())
                .generatedAt(Instant.now())
                .period(OwnerDashboardDto.DateRange.builder().from(from).to(to)
                        .previousFrom(previousFrom).previousTo(previousTo).build())
                .hostels(hostelRepository.findByOwner_UserId(ownerId).stream()
                        .sorted(Comparator.comparing(Hostel::getHostelName, Comparator.nullsLast(String::compareToIgnoreCase)))
                        .map(hostel -> OwnerDashboardDto.HostelOption.builder()
                                .hostelId(hostel.getHostelId()).hostelName(hostel.getHostelName()).build())
                        .toList())
                .summary(OwnerDashboardDto.Summary.builder()
                        .totalCollected(moneyMetric(collected, previousCollected))
                        .outstandingDues(outstanding)
                        .overdueAmount(overdue)
                        .overdueTenantCount(overdueTenantCount)
                        .occupancy(OwnerDashboardDto.Occupancy.builder()
                                .occupiedBeds(occupiedBeds).usableBeds(usableBeds).availableBeds(availableBeds)
                                .rate(percentage(occupiedBeds, usableBeds)).build())
                        .activeTenants(activeTenants)
                        .expectedCollectionsNextSevenDays(expected)
                        .build())
                .collectionPerformance(OwnerDashboardDto.CollectionPerformance.builder()
                        .obligationsDueInPeriod(dueInPeriod)
                        .paidTowardPeriodObligations(paidTowardDueInPeriod)
                        .remainingForPeriodObligations(Math.max(0, dueInPeriod - paidTowardDueInPeriod))
                        .collectionsReceivedInPeriod(collected).build())
                .collectionTrend(buildTrend(scheduleRepository.sumCompletedPaymentsByDayForOwnerDashboard(
                        ownerId, hostelId, fromStart, toExclusive, TransactionStatus.COMPLETED), from, to))
                .collectionByPaymentMethod(buildPaymentMethods(ownerId, hostelId, fromStart, toExclusive, collected))
                .alerts(buildAlerts(ownerId, hostelId, today, overdue, overdueTenantCount, expected))
                .recentPayments(recentSchedules.stream().map(schedule -> toRecentPayment(schedule, modesByTransactionId)).toList())
                .build();
    }

    private void validateRange(LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        if (from == null || to == null) throw new IllegalArgumentException("Both from and to dates are required");
        if (from.isAfter(to)) throw new IllegalArgumentException("Start date must be on or before end date");
        if (to.isAfter(today)) throw new IllegalArgumentException("Future date ranges are not supported");
        if (java.time.temporal.ChronoUnit.DAYS.between(from, to) > 365)
            throw new IllegalArgumentException("Date ranges cannot exceed 366 days");
    }

    private OwnerDashboardDto.MoneyMetric moneyMetric(long current, long previous) {
        long change = current - previous;
        BigDecimal percentage = previous == 0 ? null : BigDecimal.valueOf(change)
                .multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(previous), 1, RoundingMode.HALF_UP);
        return OwnerDashboardDto.MoneyMetric.builder().amount(current).previousAmount(previous)
                .absoluteChange(change).percentageChange(percentage).build();
    }

    private List<OwnerDashboardDto.TrendPoint> buildTrend(List<Object[]> rows, LocalDate from, LocalDate to) {
        long days = java.time.temporal.ChronoUnit.DAYS.between(from, to) + 1;
        TrendGranularity granularity = days <= 31 ? TrendGranularity.DAY
                : days <= 120 ? TrendGranularity.WEEK : TrendGranularity.MONTH;
        Map<LocalDate, Long> totals = new HashMap<>();
        for (Object[] row : rows) {
            LocalDate date = toLocalDate(row[0]);
            if (date != null) totals.merge(bucketStart(date, granularity), amount(row[1]), Long::sum);
        }
        List<OwnerDashboardDto.TrendPoint> points = new ArrayList<>();
        LocalDate bucket = bucketStart(from, granularity);
        LocalDate last = bucketStart(to, granularity);
        while (!bucket.isAfter(last)) {
            points.add(OwnerDashboardDto.TrendPoint.builder().date(bucket)
                    .amount(totals.getOrDefault(bucket, 0L)).build());
            bucket = increment(bucket, granularity);
        }
        return points;
    }

    private List<OwnerDashboardDto.PaymentMethodPoint> buildPaymentMethods(UUID ownerId, UUID hostelId,
                                                                              LocalDateTime from, LocalDateTime toExclusive,
                                                                              long collected) {
        List<OwnerDashboardDto.PaymentMethodPoint> methods = new ArrayList<>();
        long attributed = 0;
        for (Object[] row : transactionRepository.sumCompletedInstallmentPaymentsByModeForOwnerDashboard(
                ownerId, hostelId, from, toExclusive, TransactionStatus.COMPLETED)) {
            long amount = amount(row[1]);
            attributed += amount;
            methods.add(OwnerDashboardDto.PaymentMethodPoint.builder()
                    .method(((TransactionMode) row[0]).name()).amount(amount).build());
        }
        // Legacy schedules may not have a linked transaction. Retaining this bucket avoids pretending
        // that every completed collection has a known payment method.
        if (collected > attributed) methods.add(OwnerDashboardDto.PaymentMethodPoint.builder()
                .method("UNRECORDED").amount(collected - attributed).build());
        return methods;
    }

    private List<OwnerDashboardDto.DashboardAlert> buildAlerts(UUID ownerId, UUID hostelId, LocalDate today,
                                                                  long overdue, long overdueTenants, long expected) {
        List<OwnerDashboardDto.DashboardAlert> alerts = new ArrayList<>();
        if (overdue > 0) alerts.add(OwnerDashboardDto.DashboardAlert.builder().type("OVERDUE")
                .severity("HIGH").title(overdueTenants + " tenant" + (overdueTenants == 1 ? " has" : "s have") + " overdue dues")
                .description("₹" + overdue + " remains unpaid on obligations past their due date.")
                .href("/owner/collections").build());
        if (expected > 0) alerts.add(OwnerDashboardDto.DashboardAlert.builder().type("UPCOMING_DUE")
                .severity("MEDIUM").title("Collections due in the next 7 days")
                .description("₹" + expected + " is scheduled to become due between tomorrow and the next seven days.")
                .href("/owner/collections").build());
        List<RoomAllotment> expiring = allotmentRepository.findExpiringForOwnerDashboard(
                ownerId, hostelId, today, today.plusDays(30), RoomAllotmentStatus.occupyingStatuses(), PageRequest.of(0, 1)).getContent();
        if (!expiring.isEmpty()) {
            RoomAllotment allotment = expiring.get(0);
            alerts.add(OwnerDashboardDto.DashboardAlert.builder().type("AGREEMENT_EXPIRING").severity("MEDIUM")
                    .title("Agreement expiring soon")
                    .description(allotment.getTenant().getDisplayName() + " in room " + allotment.getRoom().getRoomNumber()
                            + " ends on " + allotment.getEndDate() + ".")
                    .href("/owner/agreements").build());
        }
        return alerts;
    }

    private Map<UUID, TransactionMode> paymentModes(Collection<PaymentRequestSchedule> schedules) {
        List<UUID> ids = schedules.stream().map(PaymentRequestSchedule::getTransactionId)
                .filter(java.util.Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return Map.of();
        Map<UUID, TransactionMode> result = new LinkedHashMap<>();
        for (Transaction transaction : transactionRepository.findByTransactionIdIn(ids))
            result.put(transaction.getTransactionId(), transaction.getMode());
        return result;
    }

    private OwnerDashboardDto.RecentPayment toRecentPayment(PaymentRequestSchedule schedule,
                                                              Map<UUID, TransactionMode> modes) {
        var plan = schedule.getTenantPaymentPlan();
        var allotment = plan.getRoomAllotment();
        return OwnerDashboardDto.RecentPayment.builder().scheduleId(schedule.getScheduleId())
                .tenantName(plan.getTenant().getDisplayName())
                .hostelName(allotment.getRoom().getHostel().getHostelName())
                .roomNumber(allotment.getRoom().getRoomNumber()).amount(amount(schedule.getPaidAmount()))
                .paymentMethod(modes.containsKey(schedule.getTransactionId()) ? modes.get(schedule.getTransactionId()).name() : "UNRECORDED")
                .status(schedule.getPaymentStatus().name()).paidAt(schedule.getPaidAt()).build();
    }

    private LocalDate bucketStart(LocalDate date, TrendGranularity granularity) {
        return switch (granularity) {
            case DAY -> date;
            case WEEK -> date.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
            case MONTH -> date.withDayOfMonth(1);
        };
    }

    private LocalDate increment(LocalDate date, TrendGranularity granularity) {
        return switch (granularity) {
            case DAY -> date.plusDays(1);
            case WEEK -> date.plusWeeks(1);
            case MONTH -> date.plusMonths(1);
        };
    }

    private LocalDate toLocalDate(Object value) {
        if (value instanceof LocalDate date) return date;
        if (value instanceof Date date) return date.toLocalDate();
        return value == null ? null : LocalDate.parse(value.toString());
    }

    private BigDecimal percentage(long numerator, long denominator) {
        return denominator == 0 ? BigDecimal.ZERO : BigDecimal.valueOf(numerator)
                .multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(denominator), 1, RoundingMode.HALF_UP);
    }

    private long amount(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }

    private enum TrendGranularity { DAY, WEEK, MONTH }


    public OwnerCollectionSummaryResponse getOwnerCollectionSummary(
            UUID ownerId) {

        List<RoomAllotment> allotments =allotmentService.getAllotmentsByOwnerId(ownerId);

        long totalCollected = 0L;
        long totalPending = 0L;
        long totalOverdue = 0L;
        int overdueTenantsCount = 0;

        List<OwnerCollectionSummaryResponse.TenantCollectionRow> rows =
                new ArrayList<>();

        List<RoomAllotment> sortedAllotments = allotments.stream()
                .sorted(
                        Comparator.comparing(
                                RoomAllotment::getStartDate,
                                Comparator.nullsLast(
                                        Comparator.reverseOrder()
                                )
                        )
                )
                .toList();

        for (RoomAllotment allotment : sortedAllotments) {

            TenantPaymentPlan plan = allotment.getPaymentPlanId();

            if (plan == null) {
                continue;
            }

            List<PaymentRequestSchedule> schedules =
                    paymentScheduleService.getPaymentSchedules(plan.getPlanId());

            long tenantPaid = calculateTenantPaid(schedules);

            long tenantPending = calculateTenantPending(schedules);

            List<PaymentRequestSchedule> overdueSchedules =
                    getOverdueSchedules(schedules);

            long tenantOverdue =
                    calculateTenantOverdue(overdueSchedules);

            totalCollected += tenantPaid;
            totalPending += tenantPending;
            totalOverdue += tenantOverdue;

            if (!overdueSchedules.isEmpty()) {
                overdueTenantsCount++;
            }

            rows.add(
                    buildTenantCollectionRow(
                            allotment,
                            plan,
                            overdueSchedules,
                            tenantOverdue
                    )
            );
        }

        return buildOwnerCollectionResponse(
                totalCollected,
                totalPending,
                totalOverdue,
                overdueTenantsCount,
                rows
        );
    }

    private long calculateTenantPaid(
            List<PaymentRequestSchedule> schedules) {

        return schedules.stream()
                .filter(this::isCompleted)
                .mapToLong(PaymentRequestSchedule::getPaidAmount)
                .sum();
    }

    @Deprecated
    private boolean isCompleted(PaymentRequestSchedule schedule) {
        return schedule.getPaymentStatus() ==
                TransactionStatus.COMPLETED;
    }

    private long calculateTenantPending(
            List<PaymentRequestSchedule> schedules) {

        return schedules.stream()
                .filter(s ->
                        s.getPaymentStatus() ==
                                TransactionStatus.SCHEDULED
                                || s.getPaymentStatus() ==
                                TransactionStatus.PARTIALLY_PAID
                )
                .mapToLong(s ->
                        s.getAmount() - s.getPaidAmount()
                )
                .sum();
    }

    private List<PaymentRequestSchedule> getOverdueSchedules(
            List<PaymentRequestSchedule> schedules) {

        return schedules.stream()
                .filter(this::isOverdue)
                .toList();
    }

    @Deprecated
    private boolean isOverdue(PaymentRequestSchedule schedule) {
        return schedule.getPaymentStatus() ==
                TransactionStatus.OVERDUE;
    }

    private long calculateTenantOverdue(
            List<PaymentRequestSchedule> overdueSchedules) {

        return overdueSchedules.stream()
                .mapToLong(s ->
                        s.getAmount()
                                - s.getPaidAmount()
                                + s.getLateFeeApplied()
                )
                .sum();
    }

    private OwnerCollectionSummaryResponse.TenantCollectionRow
    buildTenantCollectionRow(
            RoomAllotment allotment,
            TenantPaymentPlan plan,
            List<PaymentRequestSchedule> overdueSchedules,
            long tenantOverdue) {

        OwnerCollectionSummaryResponse.TenantCollectionRow row =
                new OwnerCollectionSummaryResponse.TenantCollectionRow();

        row.setTenantId(
                allotment.getTenant()
                        .getUserId()
                        .toString()
        );

        row.setTenantName(
                allotment.getTenant().getDisplayName()
        );

        row.setRoomNumber(
                allotment.getRoom().getRoomNumber()
        );

        row.setHostelName(
                allotment.getRoom()
                        .getHostel()
                        .getHostelName()
        );

        row.setInstallmentAmount(
                plan.getInstallmentAmount()
        );

        row.setPendingInstallments(
                plan.getPendingInstallments()
        );

        row.setOverdueInstallments(
                overdueSchedules.size()
        );

        row.setTotalOverdueAmount(
                tenantOverdue
        );

        row.setAgreementId(
                plan.getAgreementId()
        );

        row.setPlanId(
                plan.getPlanId().toString()
        );

        row.setStartDate(
                plan.getStartDate()
        );

        row.setEndDate(
                plan.getEndDate()
        );

        return row;
    }

    private OwnerCollectionSummaryResponse buildOwnerCollectionResponse(
            long totalCollected,
            long totalPending,
            long totalOverdue,
            int overdueTenantsCount,
            List<OwnerCollectionSummaryResponse.TenantCollectionRow> rows) {

        OwnerCollectionSummaryResponse response =
                new OwnerCollectionSummaryResponse();

        response.setTotalCollected(totalCollected);
        response.setTotalPending(totalPending);
        response.setTotalOverdue(totalOverdue);
        response.setActiveTenants(rows.size());
        response.setOverdueTenantsCount(overdueTenantsCount);
        response.setTenants(rows);

        return response;
    }


}
