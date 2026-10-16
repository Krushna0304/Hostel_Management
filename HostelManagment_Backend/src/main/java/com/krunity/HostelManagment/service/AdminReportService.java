package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.AdminReportDto.*;
import com.krunity.HostelManagment.enums.TransactionStatus;
import com.krunity.HostelManagment.enums.SettlementStatus;
import com.krunity.HostelManagment.enums.AgreementStatus;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
public class AdminReportService {

    private final PaymentRequestScheduleRepository paymentScheduleRepository;
    private final UserRepository userRepository;
    private final SettlementRequestRepository settlementRepository;
    private final AgreementRepository agreementRepository;

    public AdminReportService(
            PaymentRequestScheduleRepository paymentScheduleRepository,
            UserRepository userRepository,
            SettlementRequestRepository settlementRepository,
            AgreementRepository agreementRepository
    ) {
        this.paymentScheduleRepository = paymentScheduleRepository;
        this.userRepository = userRepository;
        this.settlementRepository = settlementRepository;
        this.agreementRepository = agreementRepository;
    }

    public RevenueReportResponse getRevenueReport(
            LocalDate dateFrom,
            LocalDate dateTo,
            String groupBy,
            UUID ownerId
    ) {
        log.info("Generating REVENUE report from {} to {}", dateFrom, dateTo);

        List<PaymentRequestSchedule> payments = paymentScheduleRepository.findAll().stream()
                .filter(p -> p.getPaidAt() != null)
                .filter(p -> {
                    LocalDate paidDate = p.getPaidAt().toLocalDate();
                    return !paidDate.isBefore(dateFrom) && !paidDate.isAfter(dateTo);
                })
                .filter(p -> {
                    // Apply ownerId filter if provided
                    if (ownerId == null) {
                        return true;
                    }
                    return p.getTenantPaymentPlan() != null &&
                           p.getTenantPaymentPlan().getRoomAllotment() != null &&
                           p.getTenantPaymentPlan().getRoomAllotment().getRoom() != null &&
                           p.getTenantPaymentPlan().getRoomAllotment().getRoom().getHostel() != null &&
                           p.getTenantPaymentPlan().getRoomAllotment().getRoom().getHostel().getOwner() != null &&
                           ownerId.equals(p.getTenantPaymentPlan().getRoomAllotment().getRoom().getHostel().getOwner().getUserId());
                })
                .toList();

        List<RevenueData> data = groupRevenueData(payments, groupBy != null ? groupBy : "MONTHLY");

        BigDecimal totalRevenue = payments.stream()
                .map(p -> p.getAmount() != null ? BigDecimal.valueOf(p.getAmount()) : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalCollected = payments.stream()
                .filter(p -> p.getPaymentStatus() == TransactionStatus.COMPLETED)
                .map(p -> p.getAmount() != null ? BigDecimal.valueOf(p.getAmount()) : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalPending = totalRevenue.subtract(totalCollected);

        Double collectionRate = totalRevenue.compareTo(BigDecimal.ZERO) > 0
                ? totalCollected.divide(totalRevenue, 4, RoundingMode.HALF_UP)
                        .multiply(BigDecimal.valueOf(100)).doubleValue()
                : 0.0;

        RevenueSummary summary = RevenueSummary.builder()
                .totalRevenue(totalRevenue)
                .totalCollected(totalCollected)
                .totalPending(totalPending)
                .collectionRate(collectionRate)
                .build();

        DateRange dateRange = DateRange.builder()
                .from(dateFrom)
                .to(dateTo)
                .build();

        return RevenueReportResponse.builder()
                .reportType("REVENUE")
                .dateRange(dateRange)
                .groupBy(groupBy != null ? groupBy : "MONTHLY")
                .data(data)
                .summary(summary)
                .build();
    }

    public PaymentReportResponse getPaymentReport(
            LocalDate dateFrom,
            LocalDate dateTo,
            String status,
            String mode
    ) {
        log.info("Generating PAYMENT report from {} to {}", dateFrom, dateTo);

        List<PaymentRequestSchedule> payments = paymentScheduleRepository.findAll().stream()
                .filter(p -> {
                    LocalDate targetDate = p.getPaidAt() != null 
                            ? p.getPaidAt().toLocalDate() 
                            : p.getDueDate();
                    return !targetDate.isBefore(dateFrom) && !targetDate.isAfter(dateTo);
                })
                .filter(p -> status == null || status.isEmpty() || 
                        p.getPaymentStatus().name().equalsIgnoreCase(status))
                .toList();
        
        // Group payments by mode for mode breakdown
        Map<String, List<PaymentRequestSchedule>> paymentsByMode = payments.stream()
                .collect(Collectors.groupingBy(p -> {
                    // For now, assume ONLINE mode for paid transactions, CASH for others
                    // In future, this should come from Transaction.paymentMode
                    return (p.getTransactionId() != null) ? "ONLINE" : "CASH";
                }));

        long totalPayments = payments.size();
        long completedPayments = payments.stream()
                .filter(p -> p.getPaymentStatus() == TransactionStatus.COMPLETED)
                .count();
        long failedPayments = payments.stream()
                .filter(p -> p.getPaymentStatus() == TransactionStatus.FAILED)
                .count();
        long pendingPayments = totalPayments - completedPayments - failedPayments;

        BigDecimal totalAmount = payments.stream()
                .map(p -> p.getAmount() != null ? BigDecimal.valueOf(p.getAmount()) : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal completedAmount = payments.stream()
                .filter(p -> p.getPaymentStatus() == TransactionStatus.COMPLETED)
                .map(p -> p.getAmount() != null ? BigDecimal.valueOf(p.getAmount()) : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal failedAmount = payments.stream()
                .filter(p -> p.getPaymentStatus() == TransactionStatus.FAILED)
                .map(p -> p.getAmount() != null ? BigDecimal.valueOf(p.getAmount()) : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal pendingAmount = totalAmount.subtract(completedAmount).subtract(failedAmount);

        Double successRate = totalPayments > 0
                ? (double) completedPayments / totalPayments * 100
                : 0.0;

        PaymentSummary summary = PaymentSummary.builder()
                .totalPayments(totalPayments)
                .completedPayments(completedPayments)
                .failedPayments(failedPayments)
                .pendingPayments(pendingPayments)
                .totalAmount(totalAmount)
                .completedAmount(completedAmount)
                .failedAmount(failedAmount)
                .pendingAmount(pendingAmount)
                .successRate(successRate)
                .build();

        // Build mode breakdown from actual payment data
        Map<String, ModeBreakdown> modeBreakdown = new HashMap<>();
        
        for (Map.Entry<String, List<PaymentRequestSchedule>> entry : paymentsByMode.entrySet()) {
            String paymentMode = entry.getKey();
            List<PaymentRequestSchedule> modePayments = entry.getValue();
            
            // Apply mode filter if specified
            if (mode != null && !mode.isEmpty() && !mode.equalsIgnoreCase("ALL") && 
                !mode.equalsIgnoreCase(paymentMode)) {
                continue;
            }
            
            long modeCount = modePayments.size();
            long modeCompleted = modePayments.stream()
                    .filter(p -> p.getPaymentStatus() == TransactionStatus.COMPLETED)
                    .count();
            
            BigDecimal modeAmount = modePayments.stream()
                    .map(p -> p.getAmount() != null ? BigDecimal.valueOf(p.getAmount()) : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            
            Double modeSuccessRate = modeCount > 0 
                    ? (double) modeCompleted / modeCount * 100 
                    : 0.0;
            
            modeBreakdown.put(paymentMode, ModeBreakdown.builder()
                    .count(modeCount)
                    .amount(modeAmount)
                    .successRate(modeSuccessRate)
                    .build());
        }
        
        // Ensure at least ONLINE and CASH modes are present
        if (!modeBreakdown.containsKey("ONLINE")) {
            modeBreakdown.put("ONLINE", ModeBreakdown.builder()
                    .count(0L)
                    .amount(BigDecimal.ZERO)
                    .successRate(0.0)
                    .build());
        }
        if (!modeBreakdown.containsKey("CASH")) {
            modeBreakdown.put("CASH", ModeBreakdown.builder()
                    .count(0L)
                    .amount(BigDecimal.ZERO)
                    .successRate(0.0)
                    .build());
        }

        DateRange dateRange = DateRange.builder()
                .from(dateFrom)
                .to(dateTo)
                .build();

        return PaymentReportResponse.builder()
                .reportType("PAYMENT")
                .dateRange(dateRange)
                .summary(summary)
                .modeBreakdown(modeBreakdown)
                .build();
    }

    public CollectionReportResponse getCollectionReport(
            LocalDate dateFrom,
            LocalDate dateTo,
            UUID ownerId
    ) {
        log.info("Generating COLLECTION report from {} to {}", dateFrom, dateTo);

        List<PaymentRequestSchedule> payments = paymentScheduleRepository.findAll().stream()
                .filter(p -> {
                    LocalDate dueDate = p.getDueDate();
                    return !dueDate.isBefore(dateFrom) && !dueDate.isAfter(dateTo);
                })
                .filter(p -> {
                    // Apply ownerId filter if provided
                    if (ownerId == null) {
                        return true;
                    }
                    return p.getTenantPaymentPlan() != null &&
                           p.getTenantPaymentPlan().getRoomAllotment() != null &&
                           p.getTenantPaymentPlan().getRoomAllotment().getRoom() != null &&
                           p.getTenantPaymentPlan().getRoomAllotment().getRoom().getHostel() != null &&
                           p.getTenantPaymentPlan().getRoomAllotment().getRoom().getHostel().getOwner() != null &&
                           ownerId.equals(p.getTenantPaymentPlan().getRoomAllotment().getRoom().getHostel().getOwner().getUserId());
                })
                .toList();

        BigDecimal totalDue = payments.stream()
                .map(p -> p.getAmount() != null ? BigDecimal.valueOf(p.getAmount()) : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal collected = payments.stream()
                .filter(p -> p.getPaymentStatus() == TransactionStatus.COMPLETED)
                .map(p -> p.getAmount() != null ? BigDecimal.valueOf(p.getAmount()) : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal pending = totalDue.subtract(collected);

        BigDecimal overdue = payments.stream()
                .filter(p -> p.getPaymentStatus() == TransactionStatus.OVERDUE)
                .map(p -> p.getAmount() != null ? BigDecimal.valueOf(p.getAmount()) : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Double collectionRate = totalDue.compareTo(BigDecimal.ZERO) > 0
                ? collected.divide(totalDue, 4, RoundingMode.HALF_UP)
                        .multiply(BigDecimal.valueOf(100)).doubleValue()
                : 0.0;

        long daysOverdue = payments.stream()
                .filter(p -> p.getPaymentStatus() == TransactionStatus.OVERDUE)
                .mapToLong(p -> ChronoUnit.DAYS.between(p.getDueDate(), LocalDate.now()))
                .sum();

        CollectionSummary summary = CollectionSummary.builder()
                .totalDue(totalDue)
                .collected(collected)
                .pending(pending)
                .overdue(overdue)
                .collectionRate(collectionRate)
                .daysOverdue(daysOverdue)
                .build();

        // Build byOwner list by grouping payments by owner
        Map<UUID, List<PaymentRequestSchedule>> paymentsByOwner = payments.stream()
                .filter(p -> p.getTenantPaymentPlan() != null &&
                           p.getTenantPaymentPlan().getRoomAllotment() != null &&
                           p.getTenantPaymentPlan().getRoomAllotment().getRoom() != null &&
                           p.getTenantPaymentPlan().getRoomAllotment().getRoom().getHostel() != null &&
                           p.getTenantPaymentPlan().getRoomAllotment().getRoom().getHostel().getOwner() != null)
                .collect(Collectors.groupingBy(p -> 
                        p.getTenantPaymentPlan().getRoomAllotment().getRoom().getHostel().getOwner().getUserId()));
        
        List<CollectionByOwner> byOwner = paymentsByOwner.entrySet().stream()
                .map(entry -> {
                    UUID ownerIdKey = entry.getKey();
                    List<PaymentRequestSchedule> ownerPayments = entry.getValue();
                    
                    // Get owner name from first payment
                    String ownerName = ownerPayments.stream()
                            .filter(p -> p.getTenantPaymentPlan() != null &&
                                       p.getTenantPaymentPlan().getRoomAllotment() != null &&
                                       p.getTenantPaymentPlan().getRoomAllotment().getRoom() != null &&
                                       p.getTenantPaymentPlan().getRoomAllotment().getRoom().getHostel() != null &&
                                       p.getTenantPaymentPlan().getRoomAllotment().getRoom().getHostel().getOwner() != null)
                            .map(p -> p.getTenantPaymentPlan().getRoomAllotment().getRoom().getHostel().getOwner().getDisplayName())
                            .findFirst()
                            .orElse("Unknown Owner");
                    
                    BigDecimal ownerTotalDue = ownerPayments.stream()
                            .map(p -> p.getAmount() != null ? BigDecimal.valueOf(p.getAmount()) : BigDecimal.ZERO)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    
                    BigDecimal ownerCollected = ownerPayments.stream()
                            .filter(p -> p.getPaymentStatus() == TransactionStatus.COMPLETED)
                            .map(p -> p.getAmount() != null ? BigDecimal.valueOf(p.getAmount()) : BigDecimal.ZERO)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    
                    BigDecimal ownerPending = ownerTotalDue.subtract(ownerCollected);
                    
                    Double ownerCollectionRate = ownerTotalDue.compareTo(BigDecimal.ZERO) > 0
                            ? ownerCollected.divide(ownerTotalDue, 4, RoundingMode.HALF_UP)
                                    .multiply(BigDecimal.valueOf(100)).doubleValue()
                            : 0.0;
                    
                    return CollectionByOwner.builder()
                            .ownerId(ownerIdKey)
                            .ownerName(ownerName)
                            .totalDue(ownerTotalDue)
                            .collected(ownerCollected)
                            .pending(ownerPending)
                            .collectionRate(ownerCollectionRate)
                            .build();
                })
                .sorted(Comparator.comparing(CollectionByOwner::getTotalDue).reversed())
                .toList();

        DateRange dateRange = DateRange.builder()
                .from(dateFrom)
                .to(dateTo)
                .build();

        return CollectionReportResponse.builder()
                .reportType("COLLECTION")
                .dateRange(dateRange)
                .summary(summary)
                .byOwner(byOwner)
                .build();
    }

    public UserReportResponse getUserReport(LocalDate dateFrom, LocalDate dateTo) {
        log.info("Generating USER report from {} to {}", dateFrom, dateTo);

        List<User> allUsers = userRepository.findAll();

        long totalUsers = allUsers.stream()
                .filter(u -> !u.isAdmin())
                .count();

        long owners = allUsers.stream()
                .filter(u -> u.getRole() != null && "OWNER".equals(u.getRole().getName()))
                .filter(u -> !u.isAdmin())
                .count();

        long tenants = allUsers.stream()
                .filter(u -> u.getRole() != null && "TENANT".equals(u.getRole().getName()))
                .filter(u -> !u.isAdmin())
                .count();

        long admins = allUsers.stream()
                .filter(User::isAdmin)
                .count();

        LocalDateTime monthStart = dateFrom.atStartOfDay();
        long newOwnersMonthly = allUsers.stream()
                .filter(u -> u.getRole() != null && "OWNER".equals(u.getRole().getName()))
                .filter(u -> u.getCreatedAt() != null && u.getCreatedAt().isAfter(monthStart))
                .count();

        long newTenantsMonthly = allUsers.stream()
                .filter(u -> u.getRole() != null && "TENANT".equals(u.getRole().getName()))
                .filter(u -> u.getCreatedAt() != null && u.getCreatedAt().isAfter(monthStart))
                .count();

        long activeUsers = allUsers.stream()
                .filter(User::isActive)
                .filter(u -> !u.isAdmin())
                .count();

        long inactiveUsers = totalUsers - activeUsers;

        Double activeRate = totalUsers > 0
                ? (double) activeUsers / totalUsers * 100
                : 0.0;

        UserSummary summary = UserSummary.builder()
                .totalUsers(totalUsers)
                .owners(owners)
                .tenants(tenants)
                .admins(admins)
                .newOwnersMonthly(newOwnersMonthly)
                .newTenantsMonthly(newTenantsMonthly)
                .activeUsers(activeUsers)
                .inactiveUsers(inactiveUsers)
                .activeRate(activeRate)
                .build();

        List<MonthlyGrowth> monthlyGrowth = new ArrayList<>();

        DateRange dateRange = DateRange.builder()
                .from(dateFrom)
                .to(dateTo)
                .build();

        return UserReportResponse.builder()
                .reportType("USER")
                .dateRange(dateRange)
                .summary(summary)
                .monthlyGrowth(monthlyGrowth)
                .build();
    }

    public SettlementReportResponse getSettlementReport(LocalDate dateFrom, LocalDate dateTo) {
        log.info("Generating SETTLEMENT report from {} to {}", dateFrom, dateTo);

        List<SettlementRequest> settlements = settlementRepository.findAll().stream()
                .filter(s -> s.getCreatedAt() != null)
                .filter(s -> {
                    LocalDate createdDate = s.getCreatedAt().toLocalDate();
                    return !createdDate.isBefore(dateFrom) && !createdDate.isAfter(dateTo);
                })
                .toList();

        long totalSettlements = settlements.size();
        long pendingSettlements = settlements.stream()
                .filter(s -> s.getStatus() == SettlementStatus.PENDING_OWNER_REVIEW)
                .count();
        long approvedSettlements = settlements.stream()
                .filter(s -> s.getStatus() == SettlementStatus.SETTLEMENT_APPROVED)
                .count();
        long rejectedSettlements = settlements.stream()
                .filter(s -> s.getStatus() == SettlementStatus.REJECTED)
                .count();
        long completedSettlements = settlements.stream()
                .filter(s -> s.getStatus() == SettlementStatus.COMPLETED)
                .count();

        BigDecimal totalAmount = settlements.stream()
                .map(s -> s.getFinalSettlementAmount() != null ? s.getFinalSettlementAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Double avgResolutionDays = settlements.stream()
                .filter(s -> s.getSettledAt() != null && s.getCreatedAt() != null)
                .mapToLong(s -> ChronoUnit.DAYS.between(
                        s.getCreatedAt().toLocalDate(),
                        s.getSettledAt().toLocalDate()
                ))
                .average()
                .orElse(0.0);

        SettlementSummary summary = SettlementSummary.builder()
                .totalSettlements(totalSettlements)
                .pendingSettlements(pendingSettlements)
                .approvedSettlements(approvedSettlements)
                .rejectedSettlements(rejectedSettlements)
                .completedSettlements(completedSettlements)
                .totalAmount(totalAmount)
                .avgResolutionDays(avgResolutionDays)
                .build();

        DateRange dateRange = DateRange.builder()
                .from(dateFrom)
                .to(dateTo)
                .build();

        return SettlementReportResponse.builder()
                .reportType("SETTLEMENT")
                .dateRange(dateRange)
                .summary(summary)
                .build();
    }

    public AgreementReportResponse getAgreementReport(LocalDate dateFrom, LocalDate dateTo) {
        log.info("Generating AGREEMENT report from {} to {}", dateFrom, dateTo);

        List<Agreement> agreements = agreementRepository.findAll().stream()
                .filter(a -> a.getCreatedAt() != null)
                .filter(a -> {
                    LocalDate createdDate = LocalDate.ofInstant(a.getCreatedAt(), java.time.ZoneId.systemDefault());
                    return !createdDate.isBefore(dateFrom) && !createdDate.isAfter(dateTo);
                })
                .toList();

        long totalAgreements = agreements.size();
        long activeAgreements = agreements.stream()
                .filter(a -> a.getStatus() == AgreementStatus.ACTIVE)
                .count();
        long settledAgreements = agreements.stream()
                .filter(a -> a.getStatus() == AgreementStatus.SETTLED)
                .count();
        long draftAgreements = agreements.stream()
                .filter(a -> a.getStatus() == AgreementStatus.DRAFT)
                .count();

        BigDecimal avgAgreementValue = agreements.stream()
                .filter(a -> a.getRent() != null)
                .map(Agreement::getRent)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (totalAgreements > 0) {
            avgAgreementValue = avgAgreementValue.divide(
                    BigDecimal.valueOf(totalAgreements),
                    2,
                    RoundingMode.HALF_UP
            );
        }

        Long avgTenancyDays = agreements.stream()
                .filter(a -> a.getStartDate() != null && a.getEndDate() != null)
                .mapToLong(a -> ChronoUnit.DAYS.between(a.getStartDate(), a.getEndDate()))
                .sum() / Math.max(totalAgreements, 1);

        AgreementSummary summary = AgreementSummary.builder()
                .totalAgreements(totalAgreements)
                .activeAgreements(activeAgreements)
                .settledAgreements(settledAgreements)
                .draftAgreements(draftAgreements)
                .avgAgreementValue(avgAgreementValue)
                .avgTenancyDays(avgTenancyDays)
                .build();

        DateRange dateRange = DateRange.builder()
                .from(dateFrom)
                .to(dateTo)
                .build();

        return AgreementReportResponse.builder()
                .reportType("AGREEMENT")
                .dateRange(dateRange)
                .summary(summary)
                .build();
    }

    public ExportReportResponse exportReport(ExportReportRequest request) {
        log.info("Exporting {} report in {} format", request.getReportType(), request.getFormat());
        
        // NOTE: This is a placeholder implementation.
        // Actual file generation and storage should be implemented in a future iteration.
        // For now, returning mock response to satisfy frontend integration.

        String fileName = String.format(
                "report_%s_%s.%s",
                request.getReportType().toLowerCase(),
                LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")),
                request.getFormat().toLowerCase()
        );

        return ExportReportResponse.builder()
                .success(true)
                .fileName(fileName)
                .downloadUrl("/admin/reports/export/" + fileName)
                .fileSize("N/A")
                .build();
    }

    // ─── HELPER METHODS ─────────────────────────────────────────

    private List<RevenueData> groupRevenueData(
            List<PaymentRequestSchedule> payments,
            String groupBy
    ) {
        Map<String, List<PaymentRequestSchedule>> grouped = payments.stream()
                .collect(Collectors.groupingBy(p -> {
                    LocalDate paidDate = p.getPaidAt() != null 
                            ? p.getPaidAt().toLocalDate() 
                            : p.getDueDate();
                    if ("DAILY".equalsIgnoreCase(groupBy)) {
                        return paidDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
                    } else if ("WEEKLY".equalsIgnoreCase(groupBy)) {
                        return paidDate.format(DateTimeFormatter.ofPattern("yyyy-'W'ww"));
                    } else {
                        return paidDate.format(DateTimeFormatter.ofPattern("yyyy-MM"));
                    }
                }));

        return grouped.entrySet().stream()
                .map(entry -> {
                    List<PaymentRequestSchedule> periodPayments = entry.getValue();

                    BigDecimal totalRevenue = periodPayments.stream()
                            .map(p -> p.getAmount() != null ? BigDecimal.valueOf(p.getAmount()) : BigDecimal.ZERO)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    BigDecimal collectedRevenue = periodPayments.stream()
                            .filter(p -> p.getPaymentStatus() == TransactionStatus.COMPLETED)
                            .map(p -> p.getAmount() != null ? BigDecimal.valueOf(p.getAmount()) : BigDecimal.ZERO)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    BigDecimal pendingRevenue = totalRevenue.subtract(collectedRevenue);

                    BigDecimal avgTransactionValue = totalRevenue.compareTo(BigDecimal.ZERO) > 0
                            ? totalRevenue.divide(
                                    BigDecimal.valueOf(periodPayments.size()),
                                    2,
                                    RoundingMode.HALF_UP
                            )
                            : BigDecimal.ZERO;

                    return RevenueData.builder()
                            .period(entry.getKey())
                            .totalRevenue(totalRevenue)
                            .collectedRevenue(collectedRevenue)
                            .pendingRevenue(pendingRevenue)
                            .transactionCount((long) periodPayments.size())
                            .avgTransactionValue(avgTransactionValue)
                            .build();
                })
                .sorted(Comparator.comparing(RevenueData::getPeriod))
                .toList();
    }
}
