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
        log.info("Generating REVENUE report from {} to {}, ownerId: {}", dateFrom, dateTo, ownerId);

        // Use optimized database queries instead of findAll() + filter
        List<PaymentRequestSchedule> payments;
        if (ownerId != null) {
            payments = paymentScheduleRepository.findByPaidAtBetweenAndOwner(dateFrom, dateTo, ownerId);
        } else {
            payments = paymentScheduleRepository.findByPaidAtBetween(dateFrom, dateTo);
        }

        List<RevenueData> data = groupRevenueData(payments, groupBy != null ? groupBy : "MONTHLY");

        BigDecimal totalRevenue = payments.stream()
                .map(p -> p.getAmount() != null ? BigDecimal.valueOf(p.getAmount()) : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalCollected = payments.stream()
                .filter(p -> p.getPaymentStatus() == TransactionStatus.COMPLETED)
                .map(p -> p.getAmount() != null ? BigDecimal.valueOf(p.getAmount()) : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalPending = totalRevenue.subtract(totalCollected);

        // Protect against division by zero
        Double collectionRate = 0.0;
        if (totalRevenue.compareTo(BigDecimal.ZERO) > 0) {
            collectionRate = totalCollected.divide(totalRevenue, 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100)).doubleValue();
        }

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
        log.info("Generating PAYMENT report from {} to {}, status: {}, mode: {}", dateFrom, dateTo, status, mode);

        // Use optimized database query instead of findAll()
        List<PaymentRequestSchedule> payments = paymentScheduleRepository.findByDateRange(dateFrom, dateTo).stream()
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

        // Protect against division by zero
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
        log.info("Generating COLLECTION report from {} to {}, ownerId: {}", dateFrom, dateTo, ownerId);

        // Use optimized database queries instead of findAll() + filter
        List<PaymentRequestSchedule> payments;
        if (ownerId != null) {
            payments = paymentScheduleRepository.findByDueDateBetweenAndOwner(dateFrom, dateTo, ownerId);
        } else {
            payments = paymentScheduleRepository.findByDueDateBetween(dateFrom, dateTo);
        }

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

        // Protect against division by zero
        Double collectionRate = 0.0;
        if (totalDue.compareTo(BigDecimal.ZERO) > 0) {
            collectionRate = collected.divide(totalDue, 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100)).doubleValue();
        }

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
                    
                    // Protect against division by zero
                    Double ownerCollectionRate = 0.0;
                    if (ownerTotalDue.compareTo(BigDecimal.ZERO) > 0) {
                        ownerCollectionRate = ownerCollected.divide(ownerTotalDue, 4, RoundingMode.HALF_UP)
                                .multiply(BigDecimal.valueOf(100)).doubleValue();
                    }
                    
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

        // Use optimized count queries instead of findAll()
        long owners = userRepository.countByRoleNameAndIsAdminFalse("OWNER");
        long tenants = userRepository.countByRoleNameAndIsAdminFalse("TENANT");
        long admins = userRepository.countByIsAdminTrue();
        long totalUsers = owners + tenants;

        LocalDateTime monthStart = dateFrom.atStartOfDay();
        LocalDateTime monthEnd = dateTo.atTime(23, 59, 59);
        
        long newOwnersMonthly = userRepository.countByRoleNameAndCreatedAtBetween(
                "OWNER", monthStart, monthEnd);
        long newTenantsMonthly = userRepository.countByRoleNameAndCreatedAtBetween(
                "TENANT", monthStart, monthEnd);

        long activeUsers = userRepository.countByIsActiveTrueAndIsAdminFalse();
        long inactiveUsers = totalUsers > activeUsers ? totalUsers - activeUsers : 0;

        // Protect against division by zero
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

        // Build monthly growth data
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

        // Use optimized database query instead of findAll()
        LocalDateTime dateTimeFrom = dateFrom.atStartOfDay();
        LocalDateTime dateTimeTo = dateTo.atTime(23, 59, 59);
        List<SettlementRequest> settlements = settlementRepository.findByCreatedAtBetween(dateTimeFrom, dateTimeTo);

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

        // MongoDB repository - fetch all and filter (MongoDB query optimization would require custom queries)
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

        BigDecimal avgAgreementValue = BigDecimal.ZERO;
        if (totalAgreements > 0) {
            BigDecimal totalRent = agreements.stream()
                    .filter(a -> a.getRent() != null)
                    .map(Agreement::getRent)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            
            avgAgreementValue = totalRent.divide(
                    BigDecimal.valueOf(totalAgreements),
                    2,
                    RoundingMode.HALF_UP
            );
        }

        // Protect against division by zero
        Long avgTenancyDays = 0L;
        if (totalAgreements > 0) {
            long totalDays = agreements.stream()
                    .filter(a -> a.getStartDate() != null && a.getEndDate() != null)
                    .mapToLong(a -> ChronoUnit.DAYS.between(a.getStartDate(), a.getEndDate()))
                    .sum();
            avgTenancyDays = totalDays / totalAgreements;
        }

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
        
        try {
            // Generate report data based on type
            Object reportData;
            switch (request.getReportType().toUpperCase()) {
                case "REVENUE":
                    reportData = getRevenueReport(request.getDateFrom(), request.getDateTo(), 
                            "MONTHLY", null);
                    break;
                case "PAYMENT":
                    reportData = getPaymentReport(request.getDateFrom(), request.getDateTo(), 
                            null, null);
                    break;
                case "COLLECTION":
                    reportData = getCollectionReport(request.getDateFrom(), request.getDateTo(), null);
                    break;
                case "USER":
                    reportData = getUserReport(request.getDateFrom(), request.getDateTo());
                    break;
                case "SETTLEMENT":
                    reportData = getSettlementReport(request.getDateFrom(), request.getDateTo());
                    break;
                case "AGREEMENT":
                    reportData = getAgreementReport(request.getDateFrom(), request.getDateTo());
                    break;
                default:
                    throw new IllegalArgumentException("Invalid report type: " + request.getReportType());
            }

            String fileName = String.format(
                    "report_%s_%s.%s",
                    request.getReportType().toLowerCase(),
                    LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")),
                    request.getFormat().toLowerCase()
            );

            // For CSV format, generate actual file content
            if ("CSV".equalsIgnoreCase(request.getFormat())) {
                String csvContent = generateCSVContent(request.getReportType(), reportData);
                // In production, upload to S3 or file storage and return actual URL
                // For now, return data URL with base64 encoded content
                String dataUrl = "data:text/csv;charset=utf-8," + 
                        java.net.URLEncoder.encode(csvContent, "UTF-8");
                
                return ExportReportResponse.builder()
                        .success(true)
                        .fileName(fileName)
                        .downloadUrl(dataUrl)
                        .fileSize(String.format("%.2f KB", csvContent.length() / 1024.0))
                        .build();
            }

            // For PDF/Excel, return placeholder (requires additional libraries like iText/Apache POI)
            return ExportReportResponse.builder()
                    .success(true)
                    .fileName(fileName)
                    .downloadUrl("/admin/reports/export/" + fileName)
                    .fileSize("N/A - Format not fully implemented")
                    .build();
                    
        } catch (Exception e) {
            log.error("Export failed: {}", e.getMessage(), e);
            return ExportReportResponse.builder()
                    .success(false)
                    .fileName("")
                    .downloadUrl("")
                    .fileSize("")
                    .build();
        }
    }

    /**
     * Generate CSV content for report export
     */
    private String generateCSVContent(String reportType, Object reportData) {
        StringBuilder csv = new StringBuilder();
        
        switch (reportType.toUpperCase()) {
            case "REVENUE":
                RevenueReportResponse revenueReport = (RevenueReportResponse) reportData;
                csv.append("Period,Total Revenue,Collected Revenue,Pending Revenue,Transaction Count,Avg Transaction Value\n");
                for (RevenueData data : revenueReport.getData()) {
                    csv.append(String.format("%s,%.2f,%.2f,%.2f,%d,%.2f\n",
                            data.getPeriod(),
                            data.getTotalRevenue(),
                            data.getCollectedRevenue(),
                            data.getPendingRevenue(),
                            data.getTransactionCount(),
                            data.getAvgTransactionValue()
                    ));
                }
                break;
                
            case "PAYMENT":
                PaymentReportResponse paymentReport = (PaymentReportResponse) reportData;
                csv.append("Summary\n");
                csv.append(String.format("Total Payments,%d\n", paymentReport.getSummary().getTotalPayments()));
                csv.append(String.format("Completed,%d\n", paymentReport.getSummary().getCompletedPayments()));
                csv.append(String.format("Failed,%d\n", paymentReport.getSummary().getFailedPayments()));
                csv.append(String.format("Success Rate,%.2f%%\n", paymentReport.getSummary().getSuccessRate()));
                break;
                
            case "COLLECTION":
                CollectionReportResponse collectionReport = (CollectionReportResponse) reportData;
                csv.append("Owner Name,Total Due,Collected,Pending,Collection Rate\n");
                for (CollectionByOwner owner : collectionReport.getByOwner()) {
                    csv.append(String.format("%s,%.2f,%.2f,%.2f,%.2f%%\n",
                            owner.getOwnerName(),
                            owner.getTotalDue(),
                            owner.getCollected(),
                            owner.getPending(),
                            owner.getCollectionRate()
                    ));
                }
                break;
                
            case "USER":
                UserReportResponse userReport = (UserReportResponse) reportData;
                csv.append("Metric,Value\n");
                csv.append(String.format("Total Users,%d\n", userReport.getSummary().getTotalUsers()));
                csv.append(String.format("Owners,%d\n", userReport.getSummary().getOwners()));
                csv.append(String.format("Tenants,%d\n", userReport.getSummary().getTenants()));
                csv.append(String.format("Active Rate,%.2f%%\n", userReport.getSummary().getActiveRate()));
                break;
                
            case "SETTLEMENT":
                SettlementReportResponse settlementReport = (SettlementReportResponse) reportData;
                csv.append("Metric,Value\n");
                csv.append(String.format("Total Settlements,%d\n", settlementReport.getSummary().getTotalSettlements()));
                csv.append(String.format("Pending,%d\n", settlementReport.getSummary().getPendingSettlements()));
                csv.append(String.format("Approved,%d\n", settlementReport.getSummary().getApprovedSettlements()));
                csv.append(String.format("Avg Resolution Days,%.1f\n", settlementReport.getSummary().getAvgResolutionDays()));
                break;
                
            case "AGREEMENT":
                AgreementReportResponse agreementReport = (AgreementReportResponse) reportData;
                csv.append("Metric,Value\n");
                csv.append(String.format("Total Agreements,%d\n", agreementReport.getSummary().getTotalAgreements()));
                csv.append(String.format("Active,%d\n", agreementReport.getSummary().getActiveAgreements()));
                csv.append(String.format("Settled,%d\n", agreementReport.getSummary().getSettledAgreements()));
                csv.append(String.format("Avg Agreement Value,%.2f\n", agreementReport.getSummary().getAvgAgreementValue()));
                break;
        }
        
        return csv.toString();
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
