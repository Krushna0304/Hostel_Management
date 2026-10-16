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
            AlertsSummary alerts = generateAlerts();
            RecentActivitySummary activity = generateRecentActivity();
            List<GrowthChart> growthCharts = generateGrowthCharts();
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

    private MetricsSnapshot calculateMetrics() {
        // Owner counts
        long totalOwners = userRepository.findByRole_NameAndIsAdminFalse("OWNER").size();
        long activeOwners = userRepository.findByRole_NameAndIsActiveTrueAndIsAdminFalse("OWNER").size();

        // Hostel counts
        long totalHostels = hostelRepository.count();

        // Room counts and occupancy
        List<Room> allRooms = roomRepository.findAll();
        long totalRooms = allRooms.size();
        long occupiedRooms = allRooms.stream()
                .filter(room -> room.getAvailableBeds() < room.getTotalBeds())
                .count();
        double occupancyRate = totalRooms > 0 ? (double) occupiedRooms / totalRooms * 100 : 0;

        // Tenant counts
        long totalTenants = userRepository.findByRole_NameAndIsAdminFalse("TENANT").size();
        List<RoomAllotment> activeAllotments = roomAllotmentRepository
                .findByRoomAllotmentStatus(RoomAllotmentStatus.ACTIVE);
        long activeTenants = activeAllotments.stream()
                .map(RoomAllotment::getTenant)
                .distinct()
                .count();

        // Active users
        long activeUsers = userRepository.findByIsActiveTrue().size();

        // Subscription counts
        List<OwnerSubscription> activeSubscriptions = ownerSubscriptionRepository.findByIsActiveTrue();
        long activeSubscriptionsCount = activeSubscriptions.size();
        LocalDateTime thirtyDaysFromNow = LocalDateTime.now().plusDays(30);
        long expiringSubscriptions = activeSubscriptions.stream()
                .filter(sub -> sub.getEndDate() != null && 
                        sub.getEndDate().isBefore(thirtyDaysFromNow) && 
                        sub.getEndDate().isAfter(LocalDateTime.now()))
                .count();

        // Monthly revenue — from subscription_payments (subscription payments are never stored in transactions)
        LocalDateTime monthStart = LocalDateTime.now()
                .withDayOfMonth(1)
                .withHour(0).withMinute(0).withSecond(0);
        BigDecimal monthlyRevenue = subscriptionPaymentRepository
                .findByStatusAndPaidAtAfter(PaymentStatus.COMPLETED, monthStart)
                .stream()
                .map(SubscriptionPayment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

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
                .activeSubscriptions(activeSubscriptionsCount)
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
    private AlertsSummary generateAlerts() {
        List<Alert> alerts = new ArrayList<>();

        // Pending owner verification - placeholder
        long pendingVerifications = 0;

        // Pending hostel approvals - placeholder
        long pendingApprovals = 0;

        // Expiring subscriptions
        LocalDateTime thirtyDaysFromNow = LocalDateTime.now().plusDays(30);
        List<OwnerSubscription> expiringSubscriptions = ownerSubscriptionRepository.findByIsActiveTrue()
                .stream()
                .filter(sub -> sub.getEndDate() != null && 
                        sub.getEndDate().isBefore(thirtyDaysFromNow) && 
                        sub.getEndDate().isAfter(LocalDateTime.now()))
                .collect(Collectors.toList());

        long expiringCount = expiringSubscriptions.size();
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
        List<OwnerSubscription> expiredSubscriptions = ownerSubscriptionRepository.findByIsActiveFalseOrEndDateBefore(LocalDateTime.now());
        long expiredCount = expiredSubscriptions.size();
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
        List<Transaction> failedPayments = transactionRepository
                .findByStatusAndCreatedAtAfter(TransactionStatus.FAILED, thirtyDaysAgo);
        long failedCount = failedPayments.size();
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
                .openSupportTickets(supportTicketRepository.countByStatusIn(java.util.EnumSet.of(
                        SupportTicketStatus.NEW, SupportTicketStatus.IN_PROGRESS,
                        SupportTicketStatus.WAITING_ON_CUSTOMER, SupportTicketStatus.WAITING_ON_INTERNAL)))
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
                .findByCreatedAtAfterOrderByCreatedAtDesc(sevenDaysAgo);
        recentTransactions.stream().limit(10).forEach(txn -> {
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
                .totalActivities(activities.size())
                .build();
    }

    /**
     * Generate growth charts
     */
    private List<GrowthChart> generateGrowthCharts() {
        List<GrowthChart> charts = new ArrayList<>();

        // Owner growth
        charts.add(generateOwnerGrowthChart());

        // Hostel growth
        charts.add(generateHostelGrowthChart());

        // Tenant growth
        charts.add(generateTenantGrowthChart());

        return charts;
    }

    private GrowthChart generateOwnerGrowthChart() {
        List<GrowthPoint> dataPoints = new ArrayList<>();
        long cumulativeOwners = 0;

        for (int i = 30; i >= 0; i--) {
            LocalDateTime dayStart = LocalDateTime.now().minusDays(i).withHour(0).withMinute(0).withSecond(0);
            LocalDateTime dayEnd = dayStart.plusDays(1);

            long ownersAdded = userRepository.findByRole_NameAndCreatedAtBetween("OWNER", dayStart, dayEnd).size();
            cumulativeOwners += ownersAdded;

            dataPoints.add(GrowthPoint.builder()
                    .date(dayStart.toLocalDate().toString())
                    .value(ownersAdded)
                    .cumulative(cumulativeOwners)
                    .build());
        }

        long totalOwners = userRepository.findByRole_NameAndIsAdminFalse("OWNER").size();
        double growthPercentage = 0;
        if (dataPoints.size() >= 2) {
            long previousCumulative = dataPoints.get(dataPoints.size() - 2).getCumulative();
            if (previousCumulative > 0) {
                growthPercentage = ((double)(cumulativeOwners - previousCumulative) / previousCumulative) * 100;
            }
        }

        return GrowthChart.builder()
                .title("Owner Growth")
                .metric("owners")
                .data(dataPoints)
                .currentValue(totalOwners)
                .growthPercentage(growthPercentage)
                .build();
    }

    private GrowthChart generateHostelGrowthChart() {
        List<GrowthPoint> dataPoints = new ArrayList<>();
        long cumulativeHostels = 0;

        for (int i = 30; i >= 0; i--) {
            LocalDateTime dayStart = LocalDateTime.now().minusDays(i).withHour(0).withMinute(0).withSecond(0);
            LocalDateTime dayEnd = dayStart.plusDays(1);

            long hostelsAdded = hostelRepository.findByCreatedAtBetween(dayStart, dayEnd).size();
            cumulativeHostels += hostelsAdded;

            dataPoints.add(GrowthPoint.builder()
                    .date(dayStart.toLocalDate().toString())
                    .value(hostelsAdded)
                    .cumulative(cumulativeHostels)
                    .build());
        }

        long totalHostels = hostelRepository.count();
        double growthPercentage = 0;
        if (dataPoints.size() >= 2) {
            long previousCumulative = dataPoints.get(dataPoints.size() - 2).getCumulative();
            if (previousCumulative > 0) {
                growthPercentage = ((double)(cumulativeHostels - previousCumulative) / previousCumulative) * 100;
            }
        }

        return GrowthChart.builder()
                .title("Hostel Growth")
                .metric("hostels")
                .data(dataPoints)
                .currentValue(totalHostels)
                .growthPercentage(growthPercentage)
                .build();
    }

    private GrowthChart generateTenantGrowthChart() {
        List<GrowthPoint> dataPoints = new ArrayList<>();
        long cumulativeTenants = 0;

        for (int i = 30; i >= 0; i--) {
            LocalDateTime dayStart = LocalDateTime.now().minusDays(i).withHour(0).withMinute(0).withSecond(0);
            LocalDateTime dayEnd = dayStart.plusDays(1);

            long tenantsAdded = userRepository.findByRole_NameAndCreatedAtBetween("TENANT", dayStart, dayEnd).size();
            cumulativeTenants += tenantsAdded;

            dataPoints.add(GrowthPoint.builder()
                    .date(dayStart.toLocalDate().toString())
                    .value(tenantsAdded)
                    .cumulative(cumulativeTenants)
                    .build());
        }

        long totalTenants = userRepository.findByRole_NameAndIsAdminFalse("TENANT").size();
        double growthPercentage = 0;
        if (dataPoints.size() >= 2) {
            long previousCumulative = dataPoints.get(dataPoints.size() - 2).getCumulative();
            if (previousCumulative > 0) {
                growthPercentage = ((double)(cumulativeTenants - previousCumulative) / previousCumulative) * 100;
            }
        }

        return GrowthChart.builder()
                .title("Tenant Growth")
                .metric("tenants")
                .data(dataPoints)
                .currentValue(totalTenants)
                .growthPercentage(growthPercentage)
                .build();
    }

    /**
     * Generate revenue chart
     */
    private RevenueChart generateRevenueChart() {
        List<RevenueDataPoint> dataPoints = new ArrayList<>();
        BigDecimal totalRevenue = BigDecimal.ZERO;
        long totalTransactions = 0;
        long successfulTransactions = 0;

        // Last 7 days revenue
        for (int i = 6; i >= 0; i--) {
            LocalDateTime dayStart = LocalDateTime.now().minusDays(i).withHour(0).withMinute(0).withSecond(0);
            LocalDateTime dayEnd = dayStart.plusDays(1);

            List<Transaction> dayTransactions = transactionRepository
                    .findByCreatedAtBetweenAndStatus(dayStart, dayEnd, TransactionStatus.COMPLETED);
            BigDecimal dayRevenue = dayTransactions.stream()
                    .map(t -> BigDecimal.valueOf(t.getAmount()))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            dataPoints.add(RevenueDataPoint.builder()
                    .period(dayStart.toLocalDate().toString())
                    .revenue(dayRevenue)
                    .transactionCount((long) dayTransactions.size())
                    .build());

            totalRevenue = totalRevenue.add(dayRevenue);
            successfulTransactions += dayTransactions.size();
        }

        // Calculate all transactions for success rate
        List<Transaction> allRecentTransactions = transactionRepository
                .findByCreatedAtAfterOrderByCreatedAtDesc(LocalDateTime.now().minusDays(7));
        totalTransactions = allRecentTransactions.size();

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
}
