package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.AdminPaymentDto.OwnerGatewayHealth;
import com.krunity.HostelManagment.dto.AdminPaymentDto.OwnerOption;
import com.krunity.HostelManagment.dto.AdminPaymentDto.PaymentFilter;
import com.krunity.HostelManagment.dto.AdminPaymentDto.PaymentPage;
import com.krunity.HostelManagment.dto.AdminPaymentDto.PaymentRecord;
import com.krunity.HostelManagment.dto.AdminPaymentDto.PaymentSummary;
import com.krunity.HostelManagment.dto.AdminPaymentDto.ReviewRequest;
import com.krunity.HostelManagment.enums.PaymentReviewStatus;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.ElectricityPayment;
import com.krunity.HostelManagment.model.OtherChargePayment;
import com.krunity.HostelManagment.model.OwnerRazorpayConfig;
import com.krunity.HostelManagment.model.PaymentReview;
import com.krunity.HostelManagment.model.SettlementRequest;
import com.krunity.HostelManagment.model.SubscriptionPayment;
import com.krunity.HostelManagment.model.Transaction;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.ElectricityPaymentRepository;
import com.krunity.HostelManagment.repository.OtherChargePaymentRepository;
import com.krunity.HostelManagment.repository.OwnerRazorpayConfigRepository;
import com.krunity.HostelManagment.repository.PaymentReviewRepository;
import com.krunity.HostelManagment.repository.SettlementRequestRepository;
import com.krunity.HostelManagment.repository.SubscriptionPaymentRepository;
import com.krunity.HostelManagment.repository.TransactionRepository;
import com.krunity.HostelManagment.util.ApplicationContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Read-only financial operations view over the existing payment systems. */
@Service
@Transactional(readOnly = true)
public class AdminPaymentService {

    private final TransactionRepository transactionRepository;
    private final SubscriptionPaymentRepository subscriptionPaymentRepository;
    private final ElectricityPaymentRepository electricityPaymentRepository;
    private final OtherChargePaymentRepository otherChargePaymentRepository;
    private final SettlementRequestRepository settlementRequestRepository;
    private final OwnerRazorpayConfigRepository ownerRazorpayConfigRepository;
    private final PaymentReviewRepository paymentReviewRepository;

    public AdminPaymentService(
            TransactionRepository transactionRepository,
            SubscriptionPaymentRepository subscriptionPaymentRepository,
            ElectricityPaymentRepository electricityPaymentRepository,
            OtherChargePaymentRepository otherChargePaymentRepository,
            SettlementRequestRepository settlementRequestRepository,
            OwnerRazorpayConfigRepository ownerRazorpayConfigRepository,
            PaymentReviewRepository paymentReviewRepository
    ) {
        this.transactionRepository = transactionRepository;
        this.subscriptionPaymentRepository = subscriptionPaymentRepository;
        this.electricityPaymentRepository = electricityPaymentRepository;
        this.otherChargePaymentRepository = otherChargePaymentRepository;
        this.settlementRequestRepository = settlementRequestRepository;
        this.ownerRazorpayConfigRepository = ownerRazorpayConfigRepository;
        this.paymentReviewRepository = paymentReviewRepository;
    }

    public PaymentPage getPayments(PaymentFilter filter) {
        List<PaymentRecord> records = records(filter);
        int size = Math.max(1, Math.min(filter.getPageSize() == null ? 20 : filter.getPageSize(), 100));
        int requestedPage = Math.max(0, filter.getPageNumber() == null ? 0 : filter.getPageNumber());
        int totalPages = records.isEmpty() ? 0 : (int) Math.ceil((double) records.size() / size);
        int page = totalPages == 0 ? 0 : Math.min(requestedPage, totalPages - 1);
        int from = Math.min(page * size, records.size());
        int to = Math.min(from + size, records.size());
        return PaymentPage.builder().payments(records.subList(from, to)).totalElements(records.size())
                .totalPages(totalPages).page(page).size(size).hasPreviousPage(page > 0)
                .hasNextPage(totalPages > 0 && page + 1 < totalPages).build();
    }

    public PaymentSummary getSummary(PaymentFilter filter) {
        List<PaymentRecord> records = records(filter);
        return PaymentSummary.builder()
                .completedVolume(sum(records, "COMPLETED"))
                .pendingVolume(sum(records, "PENDING", "SCHEDULED", "PARTIALLY_PAID", "PAYMENT_IN_PROGRESS",
                        "PENDING_TENANT_PAYMENT", "PENDING_OWNER_PAYMENT"))
                .failedVolume(sum(records, "FAILED", "OVERDUE"))
                .platformBillingVolume(sumByScope(records, "PLATFORM_BILLING", "COMPLETED"))
                .ownerCollectionVolume(sumByScope(records, "OWNER_COLLECTION", "COMPLETED"))
                .actionRequiredCount(records.stream().filter(PaymentRecord::isActionRequired).count())
                .openReviewCount(records.stream().filter(record -> record.getReviewStatus() == PaymentReviewStatus.OPEN).count())
                .build();
    }

    public PaymentRecord getPayment(String sourceType, UUID sourceId) {
        return records(PaymentFilter.builder().build()).stream()
                .filter(record -> record.getSourceType().equalsIgnoreCase(sourceType) && record.getSourceId().equals(sourceId))
                .findFirst().orElseThrow(() -> new NotFoundException("Payment record not found"));
    }

    @Transactional
    public PaymentRecord reviewPayment(String sourceType, UUID sourceId, ReviewRequest request) {
        if (request == null || request.getReviewStatus() == null) {
            throw new IllegalArgumentException("A review status is required");
        }
        PaymentRecord record = getPayment(sourceType, sourceId);
        String note = request.getNote() == null ? null : request.getNote().trim();
        if (note != null && note.length() > 2000) throw new IllegalArgumentException("Review note must not exceed 2000 characters");
        if (request.getReviewStatus() == PaymentReviewStatus.EXCEPTION && (note == null || note.isBlank())) {
            throw new IllegalArgumentException("An exception review requires a note");
        }
        User admin = ApplicationContext.getUser();
        PaymentReview review = paymentReviewRepository.findBySourceTypeAndSourceId(record.getSourceType(), record.getSourceId())
                .orElseGet(PaymentReview::new);
        review.setSourceType(record.getSourceType());
        review.setSourceId(record.getSourceId());
        review.setReviewStatus(request.getReviewStatus());
        review.setNote(note);
        review.setReviewedBy(admin);
        review.setReviewedAt(LocalDateTime.now());
        paymentReviewRepository.save(review);
        return getPayment(sourceType, sourceId);
    }

    public List<OwnerGatewayHealth> getOwnerGatewayHealth() {
        return ownerRazorpayConfigRepository.findAll().stream()
                .map(config -> OwnerGatewayHealth.builder().ownerId(config.getOwner().getUserId())
                        .ownerName(config.getOwner().getDisplayName()).ownerUsername(config.getOwner().getUsername())
                        .maskedKeyId(mask(config.getRazorpayKeyId())).verificationStatus(config.getVerificationStatus().name())
                        .active(config.getIsActive()).overrideDisabled(config.getMcpOverrideDisabled())
                        .overrideReason(config.getMcpOverrideReason()).lastVerifiedAt(config.getLastVerifiedAt()).build())
                .sorted(Comparator.comparing(OwnerGatewayHealth::getOwnerName, Comparator.nullsLast(String::compareToIgnoreCase)))
                .toList();
    }

    public List<OwnerOption> getOwnerOptions() {
        return records(PaymentFilter.builder().build()).stream()
                .filter(record -> record.getOwnerId() != null)
                .collect(Collectors.toMap(PaymentRecord::getOwnerId, record -> OwnerOption.builder()
                        .ownerId(record.getOwnerId()).ownerName(record.getOwnerName()).build(), (first, ignored) -> first))
                .values().stream().sorted(Comparator.comparing(OwnerOption::getOwnerName,
                        Comparator.nullsLast(String::compareToIgnoreCase))).toList();
    }

    private List<PaymentRecord> records(PaymentFilter filter) {
        Map<String, PaymentReview> reviews = paymentReviewRepository.findAll().stream()
                .collect(Collectors.toMap(this::reviewKey, review -> review, (first, ignored) -> first));
        List<PaymentRecord> records = new ArrayList<>();
        subscriptionPaymentRepository.findAll().forEach(payment -> records.add(subscriptionRecord(payment, reviews)));
        transactionRepository.findAll().forEach(transaction -> records.add(transactionRecord(transaction, reviews)));
        electricityPaymentRepository.findAll().forEach(payment -> records.add(electricityRecord(payment, reviews)));
        otherChargePaymentRepository.findAll().forEach(payment -> records.add(otherChargeRecord(payment, reviews)));
        settlementRequestRepository.findAll().forEach(settlement -> records.add(settlementRecord(settlement, reviews)));
        return records.stream().filter(record -> matches(record, filter))
                .sorted(Comparator.comparing(PaymentRecord::getOccurredAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    private PaymentRecord subscriptionRecord(SubscriptionPayment payment, Map<String, PaymentReview> reviews) {
        User owner = payment.getOwnerSubscription().getOwner();
        return withReview(PaymentRecord.builder().sourceId(payment.getPaymentId()).sourceType("SUBSCRIPTION_PAYMENT")
                .scope("PLATFORM_BILLING").paymentType(payment.getPaymentPurpose()).paymentStatus(payment.getStatus().name())
                .amount(payment.getAmount()).currency(payment.getCurrency()).mode(payment.getPaymentMethod()).provider(payment.getPaymentMethod())
                .providerOrderId(payment.getProviderOrderId()).paymentReference(payment.getPaymentReference())
                .ownerId(owner.getUserId()).ownerName(owner.getDisplayName()).payerId(owner.getUserId()).payerName(owner.getDisplayName())
                .description(payment.getPlan().getPlanName() + " subscription").occurredAt(payment.getPaidAt() == null ? payment.getCreatedAt() : payment.getPaidAt()).build(), reviews);
    }

    private PaymentRecord transactionRecord(Transaction transaction, Map<String, PaymentReview> reviews) {
        return withReview(PaymentRecord.builder().sourceId(transaction.getTransactionId()).sourceType("TENANT_TRANSACTION")
                .scope("OWNER_COLLECTION").paymentType(paymentType(transaction.getReason())).paymentStatus(transaction.getStatus().name())
                .amount(BigDecimal.valueOf(transaction.getAmount())).currency("INR").mode(transaction.getMode().name())
                .ownerId(transaction.getToUser().getUserId()).ownerName(transaction.getToUser().getDisplayName())
                .payerId(transaction.getFromUser().getUserId()).payerName(transaction.getFromUser().getDisplayName())
                .description(transaction.getReason()).occurredAt(transaction.getConfirmedAt() == null ? transaction.getCreatedAt() : transaction.getConfirmedAt()).build(), reviews);
    }

    private PaymentRecord electricityRecord(ElectricityPayment payment, Map<String, PaymentReview> reviews) {
        User owner = payment.getElectricityBill().getOwner();
        return withReview(PaymentRecord.builder().sourceId(payment.getPaymentId()).sourceType("ELECTRICITY_PAYMENT")
                .scope("OWNER_COLLECTION").paymentType("ELECTRICITY").paymentStatus(payment.getStatus().name())
                .amount(payment.getAmount()).currency("INR").mode(payment.getPaymentMode() == null ? null : payment.getPaymentMode().name())
                .provider("RAZORPAY").providerOrderId(payment.getRazorpayOrderId()).paymentReference(payment.getPaymentReference())
                .ownerId(owner.getUserId()).ownerName(owner.getDisplayName()).payerId(payment.getTenant().getUserId()).payerName(payment.getTenant().getDisplayName())
                .description("Electricity bill share").occurredAt(payment.getPaidAt() == null ? payment.getCreatedAt() : payment.getPaidAt()).build(), reviews);
    }

    private PaymentRecord otherChargeRecord(OtherChargePayment payment, Map<String, PaymentReview> reviews) {
        User owner = payment.getOtherCharge().getOwner();
        return withReview(PaymentRecord.builder().sourceId(payment.getPaymentId()).sourceType("OTHER_CHARGE_PAYMENT")
                .scope("OWNER_COLLECTION").paymentType("OTHER_CHARGE").paymentStatus(payment.getStatus().name())
                .amount(payment.getAmount()).currency("INR").mode(payment.getPaymentMode() == null ? null : payment.getPaymentMode().name())
                .paymentReference(payment.getTransactionId()).ownerId(owner.getUserId()).ownerName(owner.getDisplayName())
                .payerId(payment.getTenant().getUserId()).payerName(payment.getTenant().getDisplayName())
                .description(payment.getChargeName()).occurredAt(payment.getPaidAt() == null ? payment.getCreatedAt() : payment.getPaidAt()).build(), reviews);
    }

    private PaymentRecord settlementRecord(SettlementRequest settlement, Map<String, PaymentReview> reviews) {
        return withReview(PaymentRecord.builder().sourceId(settlement.getSettlementId()).sourceType("SETTLEMENT")
                .scope("OWNER_COLLECTION").paymentType("SETTLEMENT").paymentStatus(settlement.getStatus().name())
                .amount(settlement.getFinalSettlementAmount() == null ? BigDecimal.ZERO : settlement.getFinalSettlementAmount().abs())
                .currency("INR").paymentReference(settlement.getPaymentReference()).ownerId(settlement.getOwner().getUserId())
                .ownerName(settlement.getOwner().getDisplayName()).payerId(settlement.getTenant().getUserId())
                .payerName(settlement.getTenant().getDisplayName()).description("Settlement: " + settlement.getSettlementType())
                .occurredAt(settlement.getSettledAt() == null ? settlement.getUpdatedAt() : settlement.getSettledAt()).build(), reviews);
    }

    private PaymentRecord withReview(PaymentRecord record, Map<String, PaymentReview> reviews) {
        PaymentReview review = reviews.get(record.getSourceType() + ":" + record.getSourceId());
        record.setReviewStatus(review == null ? null : review.getReviewStatus());
        record.setReviewNote(review == null ? null : review.getNote());
        record.setReviewedBy(review == null || review.getReviewedBy() == null ? null : review.getReviewedBy().getDisplayName());
        record.setReviewedAt(review == null ? null : review.getReviewedAt());
        record.setActionRequired(review == null
                ? isProblemStatus(record.getPaymentStatus())
                : review.getReviewStatus() == PaymentReviewStatus.OPEN || review.getReviewStatus() == PaymentReviewStatus.EXCEPTION);
        return record;
    }

    private boolean matches(PaymentRecord record, PaymentFilter filter) {
        String search = lower(filter.getSearch());
        if (!search.isEmpty() && !contains(record.getSourceId().toString(), search) && !contains(record.getDescription(), search)
                && !contains(record.getOwnerName(), search) && !contains(record.getPayerName(), search)
                && !contains(record.getProviderOrderId(), search) && !contains(record.getPaymentReference(), search)) return false;
        if (!matchesValue(record.getScope(), filter.getScope()) || !matchesValue(record.getPaymentType(), filter.getPaymentType())
                || !matchesValue(record.getPaymentStatus(), filter.getPaymentStatus())) return false;
        if (filter.getReviewStatus() != null && !filter.getReviewStatus().isBlank()) {
            if ("NOT_REVIEWED".equalsIgnoreCase(filter.getReviewStatus())) {
                if (record.getReviewStatus() != null) return false;
            } else if (record.getReviewStatus() == null || !record.getReviewStatus().name().equalsIgnoreCase(filter.getReviewStatus())) return false;
        }
        if (filter.getOwnerId() != null && !filter.getOwnerId().equals(record.getOwnerId())) return false;
        if (record.getOccurredAt() != null && filter.getFromDate() != null && record.getOccurredAt().toLocalDate().isBefore(filter.getFromDate())) return false;
        return record.getOccurredAt() == null || filter.getToDate() == null || !record.getOccurredAt().toLocalDate().isAfter(filter.getToDate());
    }

    private BigDecimal sum(List<PaymentRecord> records, String... statuses) {
        return records.stream().filter(record -> List.of(statuses).contains(record.getPaymentStatus()))
                .map(PaymentRecord::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal sumByScope(List<PaymentRecord> records, String scope, String status) {
        return records.stream().filter(record -> scope.equals(record.getScope()) && status.equals(record.getPaymentStatus()))
                .map(PaymentRecord::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private String paymentType(String reason) {
        String value = lower(reason);
        if (value.contains("installment")) return "INSTALLMENT";
        if (value.contains("activation")) return "AGREEMENT_ACTIVATION";
        if (value.contains("electricity")) return "ELECTRICITY";
        if (value.contains("settlement")) return "SETTLEMENT";
        return "TENANT_PAYMENT";
    }

    private boolean isProblemStatus(String status) {
        return "FAILED".equals(status) || "OVERDUE".equals(status) || "CANCELLED".equals(status);
    }

    private boolean matchesValue(String actual, String expected) {
        return expected == null || expected.isBlank() || "ALL".equalsIgnoreCase(expected) || actual.equalsIgnoreCase(expected);
    }

    private boolean contains(String value, String search) { return lower(value).contains(search); }
    private String lower(String value) { return value == null ? "" : value.toLowerCase(Locale.ROOT); }
    private String reviewKey(PaymentReview review) { return review.getSourceType() + ":" + review.getSourceId(); }
    private String mask(String key) { return key == null || key.length() < 8 ? "Configured" : key.substring(0, 4) + "..." + key.substring(key.length() - 4); }
}
