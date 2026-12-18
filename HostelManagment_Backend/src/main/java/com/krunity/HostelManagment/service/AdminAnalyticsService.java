package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.AdminDashboardDto;
import com.krunity.HostelManagment.dto.AdminDashboardDto.*;
import com.krunity.HostelManagment.enums.PaymentStatus;
import com.krunity.HostelManagment.enums.RoomAllotmentStatus;
import com.krunity.HostelManagment.enums.SupportTicketStatus;
import com.krunity.HostelManagment.enums.TransactionStatus;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
public class AdminAnalyticsService {

    private final UserRepository userRepository;
    private final HostelRepository hostelRepository;
    private final RoomRepository roomRepository;
    private final RoomAllotmentRepository roomAllotmentRepository;
    private final OwnerSubscriptionRepository ownerSubscriptionRepository;
    private final TransactionRepository transactionRepository;
    private final SupportTicketRepository supportTicketRepository;
    private final SubscriptionPaymentRepository subscriptionPaymentRepository;

    public AdminAnalyticsService(
            UserRepository userRepository,
            HostelRepository hostelRepository,
            RoomRepository roomRepository,
            RoomAllotmentRepository roomAllotmentRepository,
            OwnerSubscriptionRepository ownerSubscriptionRepository,
            TransactionRepository transactionRepository,
            SupportTicketRepository supportTicketRepository,
            SubscriptionPaymentRepository subscriptionPaymentRepository) {
        this.userRepository = userRepository;
        this.hostelRepository = hostelRepository;
        this.roomRepository = roomRepository;
        this.roomAllotmentRepository = roomAllotmentRepository;
        this.ownerSubscriptionRepository = ownerSubscriptionRepository;
        this.transactionRepository = transactionRepository;
        this.supportTicketRepository = supportTicketRepository;
        this.subscriptionPaymentRepository = subscriptionPaymentRepository;
    }

    public AdminDashboardDto generateDashboard() {
        try {
            MetricsSnapshot metrics = calculateMetrics();
            AlertsSummary alerts = generateAlerts(metrics);
            RecentActivitySummary activity = generateRecentActivity();
            List<GrowthChart> growthCharts = generateGrowthCharts(metrics);
            RevenueChart revenueChart = generateRevenueChart();

            return AdminDashboardDto.builder()
                    .metrics(metrics)
                    .alerts(alerts)
                    .recentActivity(activity)
                    .growthCharts(growthCharts)
                    .revenueChart(revenueChart)
                    .generatedAt(LocalDateTime.now())
                    .build();
        } catch (Exception e) {
            log.error("Error generating admin dashboard", e);
            throw new RuntimeException("Failed to generate dashboard", e);
        }
    }

    public MetricsSnapshot generateMetrics() {
        return calculateMetrics();
    }

    private MetricsSnapshot calculateMetrics() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime thirtyDaysFromNow = now.plusDays(30);
        LocalDateTime monthStart = now.withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0);

        long totalOwners = userRepository.countByRoleNameAndIsAdminFalse("OWNER");
        long activeOwners = userRepository.countActiveByRoleNameAndIsAdminFalse("OWNER");
        long totalHostels = hostelRepository.count();
        long totalRooms = roomRepository.count();
        long occupiedRooms = roomRepository.countOccupiedRooms();
        double occupancyRate = totalRooms > 0 ? (double) occupiedRooms / totalRooms * 100 : 0;
        long totalTenants = userRepository.countByRoleNameAndIsAdminFalse("TENANT");
        long activeTenants = roomAllotmentRepository
                .countDistinctTenantsByRoomAllotmentStatus(RoomAllotmentStatus.ACTIVE);
        long activeUsers = userRepository.countAllActiveUsers();
        long activeSubscriptions = ownerSubscriptionRepository.countByIsActiveTrue();
        long expiringSubscriptions = ownerSubscriptionRepository
                .countActiveExpiringBetween(now, thirtyDaysFromNow);
        BigDecimal monthlyRevenue = subscriptionPaymentRepository
                .sumAmountByStatusAndPaidAtAfter(PaymentStatus.COMPLETED, monthStart);

        return MetricsSnapshot.builder()
                .totalOwners(totalOwners)
                .activeOwners(activeOwners)
                .totalHostels(totalHostels)
                .totalRooms(totalRooms)
                .occupiedRooms(occupiedRooms)
                .occupancyRate(occupancyRate)
                .totalTenants(totalTenants)
                .activeTenants(activeTenants)
                .activeUsers(activeUsers)
                .activeSubscriptions(activeSubscriptions)
                .expiringSubscriptions(expiringSubscriptions)
                .monthlySubscriptionRevenue(monthlyRevenue)
                .openSupportTickets(supportTicketRepository.countByStatusIn(java.util.EnumSet.of(
                        SupportTicketStatus.NEW, SupportTicketStatus.IN_PROGRESS,
                        SupportTicketStatus.WAITING_ON_CUSTOMER, SupportTicketStatus.WAITING_ON_INTERNAL)))
                .build();
    }

    /**
     * Generate operational alerts
     */
    private AlertsSummary generateAlerts(MetricsSnapshot metrics) {
        List<Alert> alerts = new ArrayList<>();

        // Pending owner verification - placeholder
        long pendingVerifications = 0;

        // Pending hostel approvals - placeholder
        long pendingApprovals = 0;

        long expiringCount = metrics.getExpiringSubscriptions();
        if (expiringCount > 0) {
            alerts.add(Alert.builder()
                    .type("EXPIRING_SUBSCRIPTIONS")
                    .title("Subscriptions Expiring Soon")
                    .message(expiringCount + " subscriptions expire within 30 days")
                    .severity("MEDIUM")
                    .createdAt(LocalDateTime.now())
                    .actionUrl("/admin/owner-subscriptions?status=EXPIRING_SOON")
                    .build());
        }

        // Expired subscriptions
        long expiredCount = ownerSubscriptionRepository.countExpired(LocalDateTime.now());
        if (expiredCount > 0) {
            alerts.add(Alert.builder()
                    .type("EXPIRED_SUBSCRIPTIONS")
                    .title("Subscriptions Expired")
                    .message(expiredCount + " subscriptions have expired")
                    .severity("HIGH")
                    .createdAt(LocalDateTime.now())
                    .actionUrl("/admin/owner-subscriptions?status=EXPIRED")
                    .build());
        }

        // Failed payments
        LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);
        long failedCount = subscriptionPaymentRepository
                .countByStatusAndFailedAtAfter(PaymentStatus.FAILED, thirtyDaysAgo);
        if (failedCount > 0) {
            alerts.add(Alert.builder()
                    .type("FAILED_PAYMENTS")
                    .title("Failed Payments")
                    .message(failedCount + " payments failed in the last 30 days")
                    .severity("HIGH")
                    .createdAt(LocalDateTime.now())
                    .actionUrl("/admin/payments?filter=failed")
                    .build());
        }

        return AlertsSummary.builder()
                .pendingOwnerVerifications(pendingVerifications)
                .pendingHostelApprovals(pendingApprovals)
                .expiringSubscriptionsCount(expiringCount)
                .expiredSubscriptionsCount(expiredCount)
                .failedPayments(failedCount)
                .openSupportTickets(metrics.getOpenSupportTickets())
                .recentAlerts(alerts.stream().limit(5).collect(Collectors.toList()))
                .build();
    }

    /**
     * Generate recent activity logs
     */
    private RecentActivitySummary generateRecentActivity() {
        List<ActivityLog> activities = new ArrayList<>();

        // New owners in last 7 days
        LocalDateTime sevenDaysAgo = LocalDateTime.now().minusDays(7);
        List<User> newOwners = userRepository.findByRole_NameAndCreatedAtAfter("OWNER", sevenDaysAgo);
        newOwners.forEach(owner -> activities.add(ActivityLog.builder()
                .type("NEW_OWNER")
                .title("New Owner Registered")
                .description(owner.getDisplayName() + " registered as a new owner")
                .timestamp(owner.getCreatedAt())
                .relatedEntity("Owner")
                .relatedEntityId(owner.getUserId().toString())
                .build()));

        // New hostels in last 7 days
        List<Hostel> newHostels = hostelRepository.findByCreatedAtAfter(sevenDaysAgo);
        newHostels.forEach(hostel -> activities.add(ActivityLog.builder()
                .type("NEW_HOSTEL")
                .title("New Hostel Created")
                .description(hostel.getHostelName() + " was added to the platform")
                .timestamp(hostel.getCreatedAt())
                .relatedEntity("Hostel")
                .relatedEntityId(hostel.getHostelId().toString())
                .build()));

        // Recent transactions
        List<Transaction> recentTransactions = transactionRepository
                .findTop10ByCreatedAtAfterOrderByCreatedAtDesc(sevenDaysAgo);
        recentTransactions.forEach(txn -> {
            String description = txn.getStatus().equals(TransactionStatus.COMPLETED) ?
                    "Payment received from " + txn.getFromUser().getDisplayName() :
                    "Payment failed from " + txn.getFromUser().getDisplayName();
            activities.add(ActivityLog.builder()
                    .type(txn.getStatus().equals(TransactionStatus.COMPLETED) ? 
                            "PAYMENT_SUCCESS" : "PAYMENT_FAILURE")
                    .title("Payment " + txn.getStatus())
                    .description(description)
                    .timestamp(txn.getCreatedAt())
                    .relatedEntity("Transaction")
                    .relatedEntityId(txn.getTransactionId().toString())
                    .build());
        });

        // Sort by timestamp, most recent first
        activities.sort((a, b) -> b.getTimestamp().compareTo(a.getTimestamp()));

        return RecentActivitySummary.builder()
                .activities(activities.stream().limit(10).collect(Collectors.toList()))
                .totalActivities(Math.toIntExact(
                        (long) newOwners.size()
                                + newHostels.size()
                                + transactionRepository.countByCreatedAtAfter(sevenDaysAgo)))
                .build();
    }

    /**
     * Generate growth charts
     */
    private List<GrowthChart> generateGrowthCharts(MetricsSnapshot metrics) {
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(30);
        LocalDateTime fromDate = start.atStartOfDay();
        LocalDateTime toDate = today.plusDays(1).atStartOfDay();

        Map<LocalDate, Long> ownerCounts = toDailyCounts(
                userRepository.countDailyByRoleNameBetween("OWNER", fromDate, toDate));
        Map<LocalDate, Long> hostelCounts = toDailyCounts(
                hostelRepository.countDailyCreatedBetween(fromDate, toDate));
        Map<LocalDate, Long> tenantCounts = toDailyCounts(
                userRepository.countDailyByRoleNameBetween("TENANT", fromDate, toDate));

        return List.of(
                generateGrowthChart("Owner Growth", "owners", metrics.getTotalOwners(), start, today, ownerCounts),
                generateGrowthChart("Hostel Growth", "hostels", metrics.getTotalHostels(), start, today, hostelCounts),
                generateGrowthChart("Tenant Growth", "tenants", metrics.getTotalTenants(), start, today, tenantCounts));
    }

    private GrowthChart generateGrowthChart(
            String title,
            String metric,
            long currentValue,
            LocalDate start,
            LocalDate today,
            Map<LocalDate, Long> dailyCounts) {
        List<GrowthPoint> dataPoints = new ArrayList<>();
        long cumulative = 0;
        for (LocalDate day = start; !day.isAfter(today); day = day.plusDays(1)) {
            long count = dailyCounts.getOrDefault(day, 0L);
            cumulative += count;
            dataPoints.add(GrowthPoint.builder()
                    .date(day.toString())
                    .value(count)
                    .cumulative(cumulative)
                    .build());
        }

        double growthPercentage = 0;
        if (dataPoints.size() >= 2) {
            long previousCumulative = dataPoints.get(dataPoints.size() - 2).getCumulative();
            if (previousCumulative > 0) {
                growthPercentage = ((double) (cumulative - previousCumulative) / previousCumulative) * 100;
            }
        }

        return GrowthChart.builder()
                .title(title)
                .metric(metric)
                .data(dataPoints)
                .currentValue(currentValue)
                .growthPercentage(growthPercentage)
                .build();
    }

    private Map<LocalDate, Long> toDailyCounts(List<Object[]> rows) {
        Map<LocalDate, Long> counts = new HashMap<>();
        for (Object[] row : rows) {
            LocalDate date = toLocalDate(row[0]);
            long count = ((Number) row[1]).longValue();
            counts.put(date, count);
        }
        return counts;
    }

    private LocalDate toLocalDate(Object value) {
        if (value instanceof LocalDate date) {
            return date;
        }
        if (value instanceof java.sql.Date date) {
            return date.toLocalDate();
        }
        throw new IllegalStateException("Unsupported date value from dashboard aggregate: " + value);
    }

    /**
     * Generate revenue chart
     */
    private RevenueChart generateRevenueChart() {
        List<RevenueDataPoint> dataPoints = new ArrayList<>();
        BigDecimal totalRevenue = BigDecimal.ZERO;
        long totalTransactions = transactionRepository.countByCreatedAtAfter(LocalDateTime.now().minusDays(7));
        long successfulTransactions = 0;

        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(6);
        LocalDateTime fromDate = start.atStartOfDay();
        LocalDateTime toDate = today.plusDays(1).atStartOfDay();
        Map<LocalDate, Object[]> dailyMetrics = new HashMap<>();
        for (Object[] row : transactionRepository.getDailyRevenueAndTransactionCounts(fromDate, toDate)) {
            dailyMetrics.put(toLocalDate(row[0]), row);
        }

        for (LocalDate day = start; !day.isAfter(today); day = day.plusDays(1)) {
            Object[] row = dailyMetrics.get(day);
            BigDecimal dayRevenue = row == null ? BigDecimal.ZERO : toBigDecimal(row[1]);
            long dayTransactionCount = row == null ? 0 : ((Number) row[3]).longValue();
            dataPoints.add(RevenueDataPoint.builder()
                    .period(day.toString())
                    .revenue(dayRevenue)
                    .transactionCount(dayTransactionCount)
                    .build());

            totalRevenue = totalRevenue.add(dayRevenue);
            successfulTransactions += dayTransactionCount;
        }

        double successRate = totalTransactions > 0 ? 
                ((double) successfulTransactions / totalTransactions) * 100 : 0;

        return RevenueChart.builder()
                .title("Revenue Trend (Last 7 Days)")
                .interval("daily")
                .data(dataPoints)
                .totalRevenue(totalRevenue)
                .totalTransactions(totalTransactions)
                .successRate(successRate)
                .build();
    }

    private BigDecimal toBigDecimal(Object value) {
        if (value instanceof BigDecimal amount) {
            return amount;
        }
        if (value instanceof Number amount) {
            return BigDecimal.valueOf(amount.longValue());
        }
        throw new IllegalStateException("Unsupported revenue value from dashboard aggregate: " + value);
    }
}
