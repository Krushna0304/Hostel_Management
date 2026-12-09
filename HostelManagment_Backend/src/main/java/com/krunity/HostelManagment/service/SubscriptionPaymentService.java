package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.exception.DuplicateSubscriptionException;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.*;
import com.krunity.HostelManagment.enums.InvoiceStatus;
import com.krunity.HostelManagment.enums.PaymentStatus;
import com.krunity.HostelManagment.enums.SubscriptionStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Subscription Payment Service
 * Handles payment-triggered subscription creation and renewals
 * Integrates with payment gateway callbacks to activate subscriptions
 */
@Service
@Slf4j
@Transactional
public class SubscriptionPaymentService {

    private final OwnerSubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanVersionRepository versionRepository;
    private final OwnerSubscriptionFeatureRepository ownerFeatureRepository;
    private final OwnerFeatureUsageRepository featureUsageRepository;
    private final SubscriptionAuditTrailRepository auditTrailRepository;
    private final SubscriptionTransitionService transitionService;
    private final SubscriptionAuditTrailService auditService;
    private final UserRepository userRepository;
    private final SubscriptionPaymentRepository subscriptionPaymentRepository;
    private final SubscriptionPaymentAttemptRepository subscriptionPaymentAttemptRepository;
    private final SubscriptionInvoiceRepository subscriptionInvoiceRepository;
    private final OwnerSubscriptionEntitlementService entitlementService;
    private final AutoRenewalService autoRenewalService;
    private SubscriptionPlanVersionRepository subscriptionPlanVersionRepository;

    public SubscriptionPaymentService(
            OwnerSubscriptionRepository subscriptionRepository,
            SubscriptionPlanVersionRepository versionRepository,
            OwnerSubscriptionFeatureRepository ownerFeatureRepository,
            OwnerFeatureUsageRepository featureUsageRepository,
            SubscriptionAuditTrailRepository auditTrailRepository,
            SubscriptionTransitionService transitionService,
            SubscriptionAuditTrailService auditService,
            UserRepository userRepository,
            SubscriptionPaymentRepository subscriptionPaymentRepository,
            SubscriptionPaymentAttemptRepository subscriptionPaymentAttemptRepository,
            SubscriptionInvoiceRepository subscriptionInvoiceRepository,
            OwnerSubscriptionEntitlementService entitlementService,
            AutoRenewalService autoRenewalService
    ) {
        this.subscriptionRepository = subscriptionRepository;
        this.versionRepository = versionRepository;
        this.ownerFeatureRepository = ownerFeatureRepository;
        this.featureUsageRepository = featureUsageRepository;
        this.auditTrailRepository = auditTrailRepository;
        this.transitionService = transitionService;
        this.auditService = auditService;
        this.userRepository = userRepository;
        this.subscriptionPaymentRepository = subscriptionPaymentRepository;
        this.subscriptionPaymentAttemptRepository = subscriptionPaymentAttemptRepository;
        this.subscriptionInvoiceRepository = subscriptionInvoiceRepository;
        this.entitlementService = entitlementService;
        this.autoRenewalService = autoRenewalService;
        this.subscriptionPlanVersionRepository = versionRepository;
    }

    /** Creates the durable payment attempt after the provider has issued an order. */
    public SubscriptionPayment createPaymentAttempt(
            UUID ownerId,
            UUID versionId,
            String billingCycle,
            BigDecimal amount,
            String providerOrderId,
            String paymentMethod
    ) {
        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new NotFoundException("Owner not found: " + ownerId));
        SubscriptionPlanVersion version = versionRepository.findById(versionId)
                .orElseThrow(() -> new NotFoundException("Subscription version not found: " + versionId));
        billingCycle = BillingCyclePricing.normalize(billingCycle);
        BillingCyclePricing.priceFor(version, billingCycle);

        OwnerSubscription subscription = subscriptionRepository.findByOwnerAndStatus(ownerId, SubscriptionStatus.PENDING_PAYMENT)
                .orElseGet(() -> subscriptionRepository.findMostRecentByOwner_UserId(ownerId).orElse(null));

        if (subscription == null) {
            LocalDateTime now = LocalDateTime.now();
            subscription = OwnerSubscription.builder()
                    .owner(owner)
                    .version(version)
                    .status(SubscriptionStatus.PENDING_PAYMENT)
                    .pricePaid(amount)
                    .billingCycle(billingCycle)
                    .startDate(now)
                    .endDate(now)
                    .isActive(true)
                    .build();
            subscription = subscriptionRepository.save(subscription);
        }

        LocalDate periodStart = LocalDate.now();
        SubscriptionPayment payment = SubscriptionPayment.builder()
                .ownerSubscription(subscription)
                .version(version)
                .plan(version.getPlan())
                .amount(amount)
                .currency("INR")
                .billingCycle(billingCycle)
                .billingPeriodStart(periodStart)
                .billingPeriodEnd(calculateNextRenewalDate(periodStart, billingCycle).minusDays(1))
                .dueDate(periodStart)
                .status(PaymentStatus.PENDING)
                .paymentMethod(paymentMethod)
                .providerOrderId(providerOrderId)
                .build();

        return subscriptionPaymentRepository.save(payment);
    }

    /** Records an upgrade charge against the existing active subscription. */
    public SubscriptionPayment createUpgradePaymentAttempt(
            UUID ownerId,
            UUID subscriptionId,
            UUID targetVersionId,
            String billingCycle,
            BigDecimal amount,
            String providerOrderId,
            String paymentMethod,
            UUID transitionId
    ) {
        OwnerSubscription subscription = subscriptionRepository.findByOwnerSubscriptionIdAndOwner_UserId(subscriptionId, ownerId)
                .orElseThrow(() -> new NotFoundException("Active subscription not found for upgrade payment"));
        SubscriptionPlanVersion target = versionRepository.findById(targetVersionId)
                .orElseThrow(() -> new NotFoundException("Subscription version not found: " + targetVersionId));
        LocalDate today = LocalDate.now();
        return subscriptionPaymentRepository.save(SubscriptionPayment.builder()
                .ownerSubscription(subscription).version(target).plan(target.getPlan()).amount(amount).currency("INR")
                .billingCycle(billingCycle).billingPeriodStart(today)
                .billingPeriodEnd(subscription.getNextRenewalDate().minusDays(1)).dueDate(today)
                .status(PaymentStatus.PENDING).paymentMethod(paymentMethod).providerOrderId(providerOrderId)
                .paymentPurpose("UPGRADE").transitionId(transitionId).build());
    }

    /** Returns the single pending checkout for an upgrade so a retry never creates another chargeable order. */
    @Transactional(readOnly = true)
    public Optional<SubscriptionPayment> findOpenUpgradePaymentAttempt(UUID ownerId, UUID transitionId) {
        return subscriptionPaymentRepository.findByTransitionIdAndStatus(transitionId, PaymentStatus.PENDING)
                .map(payment -> {
                    if (!"UPGRADE".equals(payment.getPaymentPurpose())
                            || !payment.getOwnerSubscription().getOwner().getUserId().equals(ownerId)) {
                        throw new IllegalArgumentException("This payment order does not belong to the current owner");
                    }
                    return payment;
                });
    }

    public Optional<SubscriptionPayment> findOpenBillingCycleChangePaymentAttempt(UUID ownerId, UUID transitionId) {
        return subscriptionPaymentRepository.findByTransitionIdAndStatus(transitionId, PaymentStatus.PENDING)
                .map(payment -> {
                    if (!"BILLING_CYCLE_CHANGE".equals(payment.getPaymentPurpose())
                            || !payment.getOwnerSubscription().getOwner().getUserId().equals(ownerId)) {
                        throw new IllegalArgumentException("This payment order does not belong to the current owner");
                    }
                    return payment;
                });
    }

    public SubscriptionPayment createBillingCycleChangePaymentAttempt(UUID ownerId, UUID subscriptionId, UUID targetVersionId,
            String targetBillingCycle, BigDecimal amount, String providerOrderId, String paymentMethod, UUID transitionId) {
        OwnerSubscription subscription = subscriptionRepository.findByOwnerSubscriptionIdAndOwner_UserId(subscriptionId, ownerId)
                .orElseThrow(() -> new NotFoundException("Active subscription not found for billing-cycle payment"));
        SubscriptionPlanVersion target = versionRepository.findById(targetVersionId)
                .orElseThrow(() -> new NotFoundException("Subscription version not found for billing-cycle payment"));
        LocalDate start = subscription.getNextRenewalDate();
        if (start == null) throw new IllegalStateException("Subscription has no renewal date");
        return subscriptionPaymentRepository.save(SubscriptionPayment.builder().ownerSubscription(subscription)
                .version(target).plan(target.getPlan()).amount(amount).currency("INR")
                .billingCycle(targetBillingCycle).billingPeriodStart(start)
                .billingPeriodEnd(BillingCyclePricing.nextRenewalDate(start, targetBillingCycle).minusDays(1)).dueDate(start)
                .status(PaymentStatus.PENDING).paymentMethod(paymentMethod).providerOrderId(providerOrderId)
                .paymentPurpose("BILLING_CYCLE_CHANGE").transitionId(transitionId).build());
    }

    /** Records payment for a prepaid change that will be applied only at the next renewal. */
    public SubscriptionPayment createFutureTransitionPaymentAttempt(UUID ownerId, UUID subscriptionId, UUID targetVersionId,
            String targetBillingCycle, BigDecimal amount, String providerOrderId, String paymentMethod, UUID transitionId) {
        OwnerSubscription subscription = subscriptionRepository.findByOwnerSubscriptionIdAndOwner_UserId(subscriptionId, ownerId)
                .orElseThrow(() -> new NotFoundException("Active subscription not found for future transition payment"));
        SubscriptionPlanVersion target = versionRepository.findById(targetVersionId)
                .orElseThrow(() -> new NotFoundException("Subscription version not found for future transition payment"));
        LocalDate start = subscription.getNextRenewalDate();
        if (start == null) throw new IllegalStateException("Subscription has no renewal date");
        return subscriptionPaymentRepository.save(SubscriptionPayment.builder().ownerSubscription(subscription)
                .version(target).plan(target.getPlan()).amount(amount).currency("INR").billingCycle(targetBillingCycle)
                .billingPeriodStart(start).billingPeriodEnd(BillingCyclePricing.nextRenewalDate(start, targetBillingCycle).minusDays(1))
                .dueDate(start).status(PaymentStatus.PENDING).paymentMethod(paymentMethod).providerOrderId(providerOrderId)
                .paymentPurpose("FUTURE_TRANSITION").transitionId(transitionId).build());
    }

    public Optional<SubscriptionPayment> findOpenFutureTransitionPaymentAttempt(UUID ownerId, UUID transitionId) {
        return subscriptionPaymentRepository.findByTransitionIdAndStatus(transitionId, PaymentStatus.PENDING).map(payment -> {
            if (!"FUTURE_TRANSITION".equals(payment.getPaymentPurpose())
                    || !payment.getOwnerSubscription().getOwner().getUserId().equals(ownerId)) {
                throw new IllegalArgumentException("This payment order does not belong to the current owner");
            }
            return payment;
        });
    }

    /**
     * Completes exactly one provider order. Repeated verification of the same successful
     * payment is safe and returns the already activated subscription.
     */
    public OwnerSubscription completePayment(UUID ownerId, UUID versionId, String billingCycle, String orderId, String paymentId) {
        SubscriptionPayment payment = subscriptionPaymentRepository.findByProviderOrderIdForUpdate(orderId)
                .orElseThrow(() -> new NotFoundException("No subscription payment attempt exists for this order"));

        if (!payment.getOwnerSubscription().getOwner().getUserId().equals(ownerId)) {
            throw new IllegalArgumentException("This payment order does not belong to the current owner");
        }
        if (!payment.getVersion().getVersionId().equals(versionId)
                || !payment.getBillingCycle().equalsIgnoreCase(billingCycle)) {
            throw new IllegalArgumentException("Payment order does not match the selected subscription plan");
        }
        return completeRecordedPayment(payment, paymentId);
    }

    /** Records a browser-reported gateway failure without closing the payment order. */
    public void recordPaymentFailure(UUID ownerId, String orderId, String reason, String providerPaymentId) {
        SubscriptionPayment payment = subscriptionPaymentRepository.findByProviderOrderIdForUpdate(orderId)
                .orElseThrow(() -> new NotFoundException("No subscription payment attempt exists for this order"));
        if (!payment.getOwnerSubscription().getOwner().getUserId().equals(ownerId)) {
            throw new IllegalArgumentException("This payment order does not belong to the current owner");
        }
        recordAttemptFailure(payment, reason, providerPaymentId, "CLIENT", false);
    }

    /** Used by the signed payment-provider webhook when the browser callback was not received. */
    public void completePaymentFromWebhook(String orderId, String paymentId) {
        SubscriptionPayment payment = subscriptionPaymentRepository.findByProviderOrderIdForUpdate(orderId)
                .orElseThrow(() -> new NotFoundException("No subscription payment attempt exists for this order"));
        completeRecordedPayment(payment, paymentId);
    }

    /** Records a gateway-confirmed failure without trusting a browser-supplied owner ID. */
    public void recordPaymentFailureFromWebhook(String orderId, String providerPaymentId, String reason) {
        SubscriptionPayment payment = subscriptionPaymentRepository.findByProviderOrderIdForUpdate(orderId)
                .orElseThrow(() -> new NotFoundException("No subscription payment attempt exists for this order"));
        recordAttemptFailure(payment, reason, providerPaymentId, "WEBHOOK", true);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getPaymentHistory(UUID ownerId, Pageable pageable) {
        Page<SubscriptionPayment> page = subscriptionPaymentRepository
                .findByOwnerSubscription_Owner_UserIdOrderByCreatedAtDesc(ownerId, pageable);
        List<Map<String, Object>> payments = page.getContent().stream().map(payment -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("paymentId", payment.getPaymentId());
            item.put("amount", payment.getAmount());
            item.put("paymentStatus", payment.getStatus());
            item.put("paymentMethod", payment.getPaymentMethod());
            item.put("transactionId", payment.getPaymentReference());
            item.put("paymentDate", payment.getPaidAt() != null ? payment.getPaidAt() : payment.getCreatedAt());
            item.put("providerOrderId", payment.getProviderOrderId());
            long failedAttemptCount = subscriptionPaymentAttemptRepository
                    .countBySubscriptionPayment_PaymentIdAndStatus(payment.getPaymentId(), PaymentStatus.FAILED);
            item.put("failedAttemptCount", failedAttemptCount);
            subscriptionPaymentAttemptRepository
                    .findFirstBySubscriptionPayment_PaymentIdAndStatusOrderByOccurredAtDesc(payment.getPaymentId(), PaymentStatus.FAILED)
                    .ifPresent(attempt -> {
                        item.put("lastFailureReason", attempt.getFailureReason());
                        item.put("lastFailedAt", attempt.getOccurredAt());
                    });
            return item;
        }).toList();
        return pagedResult("payments", payments, page);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getInvoices(UUID ownerId, Pageable pageable) {
        Page<SubscriptionInvoice> page = subscriptionInvoiceRepository
                .findByOwnerSubscription_Owner_UserIdOrderByCreatedAtDesc(ownerId, pageable);
        List<Map<String, Object>> invoices = page.getContent().stream().map(invoice -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("invoiceId", invoice.getInvoiceId());
            item.put("invoiceNumber", invoice.getInvoiceNumber());
            item.put("billingPeriodStart", invoice.getBillingPeriodStart());
            item.put("billingPeriodEnd", invoice.getBillingPeriodEnd());
            item.put("totalAmount", invoice.getTotalAmount());
            item.put("invoiceStatus", invoice.getStatus());
            item.put("dueDate", invoice.getDueDate());
            return item;
        }).toList();
        return pagedResult("invoices", invoices, page);
    }

    @Transactional(readOnly = true)
    public String getInvoiceReceipt(UUID ownerId, UUID invoiceId) {
        SubscriptionInvoice invoice = subscriptionInvoiceRepository.findByInvoiceIdAndOwnerSubscription_Owner_UserId(invoiceId, ownerId)
                .orElseThrow(() -> new NotFoundException("Subscription invoice not found"));
        return "Subscription receipt\n\n"
                + "Invoice: " + invoice.getInvoiceNumber() + "\n"
                + "Plan: " + invoice.getPlanName() + "\n"
                + "Period: " + invoice.getBillingPeriodStart() + " to " + invoice.getBillingPeriodEnd() + "\n"
                + "Amount: INR " + invoice.getTotalAmount() + "\n"
                + "Status: " + invoice.getStatus() + "\n"
                + "Payment reference: " + invoice.getPayment().getPaymentReference() + "\n";
    }

    private Map<String, Object> pagedResult(String key, List<Map<String, Object>> content, Page<?> page) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put(key, content);
        result.put("totalElements", page.getTotalElements());
        result.put("totalPages", page.getTotalPages());
        result.put("page", page.getNumber());
        result.put("size", page.getSize());
        return result;
    }

    private OwnerSubscription completeRecordedPayment(SubscriptionPayment payment, String paymentId) {
        if (payment.getStatus() == PaymentStatus.COMPLETED) {
            if (!paymentId.equals(payment.getPaymentReference())) {
                throw new IllegalStateException("This payment order has already been completed");
            }
            return payment.getOwnerSubscription();
        }
        if (payment.getStatus() == PaymentStatus.REFUNDED || payment.getStatus() == PaymentStatus.CANCELLED) {
            throw new IllegalStateException("This payment order can no longer be completed");
        }

        OwnerSubscription subscription = "UPGRADE".equals(payment.getPaymentPurpose())
                ? transitionService.completePaidUpgrade(payment.getOwnerSubscription().getOwner().getUserId(),
                        payment.getTransitionId(), payment.getAmount(), paymentId)
                : "BILLING_CYCLE_CHANGE".equals(payment.getPaymentPurpose())
                ? completePaidBillingCycleChange(payment, paymentId)
                : "FUTURE_TRANSITION".equals(payment.getPaymentPurpose())
                ? transitionService.completePaidFutureTransition(payment.getOwnerSubscription().getOwner().getUserId(),
                        payment.getTransitionId(), payment.getAmount(), paymentId)
                : activateSubscription(payment.getOwnerSubscription(), payment.getVersion(), payment.getAmount(), payment.getBillingCycle());
        if (!"UPGRADE".equals(payment.getPaymentPurpose()) && !"BILLING_CYCLE_CHANGE".equals(payment.getPaymentPurpose())
                && !"FUTURE_TRANSITION".equals(payment.getPaymentPurpose())) {
            entitlementService.replaceEntitlements(subscription, payment.getVersion());
        }
        payment.setOwnerSubscription(subscription);
        payment.setPaymentReference(paymentId);
        payment.setStatus(PaymentStatus.COMPLETED);
        payment.setPaidAt(LocalDateTime.now());
        payment.setFailedAt(null);
        payment.setFailureReason(null);
        subscriptionPaymentRepository.save(payment);
        recordSuccessfulAttempt(payment, paymentId);
        createPaidInvoice(payment, subscription);

        if (!"UPGRADE".equals(payment.getPaymentPurpose()) && !"BILLING_CYCLE_CHANGE".equals(payment.getPaymentPurpose())
                && !"FUTURE_TRANSITION".equals(payment.getPaymentPurpose())) {
            auditService.logTransition(
                    subscription.getOwnerSubscriptionId(), subscription.getOwner().getUserId(), "ACTIVATED_AFTER_PAYMENT",
                    null, payment.getVersion().getVersionId(), null, payment.getAmount(), null,
                    "Payment received via gateway: " + paymentId, "PAYMENT_GATEWAY"
            );
        }
        return subscription;
    }

    private OwnerSubscription completePaidBillingCycleChange(SubscriptionPayment payment, String paymentId) {
        OwnerSubscription subscription = payment.getOwnerSubscription();
        // Stop the old mandate immediately after verified payment, not at the boundary, so it
        // cannot independently debit the old frequency alongside this prepaid new period.
        autoRenewalService.prepareForBillingCycleChange(subscription);
        transitionService.completePaidBillingCycleChange(subscription.getOwner().getUserId(), payment.getTransitionId(), payment.getAmount(), paymentId);
        return subscription;
    }

    private void recordAttemptFailure(SubscriptionPayment payment, String reason, String providerPaymentId, String source, boolean providerConfirmed) {
        if (payment.getStatus() == PaymentStatus.COMPLETED
                || payment.getStatus() == PaymentStatus.REFUNDED
                || payment.getStatus() == PaymentStatus.CANCELLED) {
            return;
        }
        String normalizedReason = reason == null || reason.isBlank() ? "Payment was not completed" : reason;
        SubscriptionPaymentAttempt attempt = findAttempt(payment, providerPaymentId)
                .orElseGet(() -> SubscriptionPaymentAttempt.builder()
                        .subscriptionPayment(payment)
                        .providerPaymentId(blankToNull(providerPaymentId))
                        .status(PaymentStatus.FAILED)
                        .occurredAt(LocalDateTime.now())
                        .build());
        attempt.setStatus(PaymentStatus.FAILED);
        attempt.setFailureReason(normalizedReason);
        attempt.setSource(source);
        attempt.setProviderConfirmed(attempt.isProviderConfirmed() || providerConfirmed);
        subscriptionPaymentAttemptRepository.save(attempt);

        // This is only a summary of the most recent failed attempt. The order itself remains
        // PENDING so Razorpay can accept a later successful attempt for the same order ID.
        payment.setFailedAt(attempt.getOccurredAt());
        payment.setFailureReason(normalizedReason);
        subscriptionPaymentRepository.save(payment);
        logPaymentFailure(payment, reason, "PAYMENT_FAILED");
    }

    private void recordSuccessfulAttempt(SubscriptionPayment payment, String providerPaymentId) {
        SubscriptionPaymentAttempt attempt = findAttempt(payment, providerPaymentId)
                .orElseGet(() -> SubscriptionPaymentAttempt.builder()
                        .subscriptionPayment(payment)
                        .providerPaymentId(blankToNull(providerPaymentId))
                        .occurredAt(LocalDateTime.now())
                        .build());
        attempt.setStatus(PaymentStatus.COMPLETED);
        attempt.setFailureReason(null);
        attempt.setSource("VERIFICATION");
        attempt.setProviderConfirmed(true);
        subscriptionPaymentAttemptRepository.save(attempt);
    }

    private Optional<SubscriptionPaymentAttempt> findAttempt(SubscriptionPayment payment, String providerPaymentId) {
        String normalizedProviderPaymentId = blankToNull(providerPaymentId);
        if (normalizedProviderPaymentId == null) {
            return Optional.empty();
        }
        return subscriptionPaymentAttemptRepository
                .findFirstBySubscriptionPayment_PaymentIdAndProviderPaymentId(payment.getPaymentId(), normalizedProviderPaymentId);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private void logPaymentFailure(SubscriptionPayment payment, String reason, String transitionType) {
        OwnerSubscription subscription = payment.getOwnerSubscription();
        SubscriptionPlanVersion fromVersion = subscription.getVersion();
        auditService.logTransition(subscription.getOwnerSubscriptionId(), subscription.getOwner().getUserId(), transitionType,
                fromVersion == null ? null : fromVersion.getVersionId(), payment.getVersion().getVersionId(),
                fromVersion == null ? null : subscription.getPricePaid(), payment.getAmount(), null,
                reason == null || reason.isBlank() ? "Payment was not completed" : reason, "PAYMENT_GATEWAY");
    }

    private void createPaidInvoice(SubscriptionPayment payment, OwnerSubscription subscription) {
        if (subscriptionInvoiceRepository.findByPayment_PaymentId(payment.getPaymentId()).isPresent()) {
            return;
        }
        String invoiceNumber = "SUB-" + payment.getPaymentId().toString().replace("-", "").toUpperCase();
        SubscriptionInvoice invoice = SubscriptionInvoice.builder()
                .ownerSubscription(subscription)
                .payment(payment)
                .invoiceNumber(invoiceNumber)
                .invoiceDate(LocalDate.now())
                .dueDate(payment.getDueDate())
                .billingPeriodStart(payment.getBillingPeriodStart())
                .billingPeriodEnd(payment.getBillingPeriodEnd())
                .planName(payment.getVersion().getPlan().getPlanName())
                .planPrice(payment.getAmount())
                .totalAmount(payment.getAmount())
                .status(InvoiceStatus.PAID)
                .build();
        subscriptionInvoiceRepository.save(invoice);
    }

    /**
     * Handle successful subscription payment
     * Called when owner purchases a subscription via payment gateway
     * 
     * This method:
     * 1. Validates the request and prevents duplicate purchases
     * 2. Fetches or creates subscription record
     * 3. Activates subscription immediately (for NEW purchases)
     * 4. Logs the transition in audit trail
     * 5. Resets usage counters
     *
     * @param ownerId - Owner UUID
     * @param versionId - Subscription plan version ID
     * @param pricePaid - Amount paid by owner (may differ from version price due to discounts/coupons)
     * @param billingCycle - Billing interval (MONTHLY, ANNUAL)
     * @param paymentId - External payment ID for reference
     * @return Created or updated subscription
     */
    public OwnerSubscription handleSubscriptionPaymentSuccess(
            UUID ownerId,
            UUID versionId,
            BigDecimal pricePaid,
            String billingCycle,
            String paymentId
    ) {
        log.info("Processing successful subscription payment - ownerId: {}, versionId: {}, paymentId: {}",
                 ownerId, versionId, paymentId);

        // Fetch owner
        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new NotFoundException("Owner not found: " + ownerId));

        // Fetch version
        SubscriptionPlanVersion version = versionRepository.findById(versionId)
                .orElseThrow(() -> new NotFoundException("Subscription version not found: " + versionId));
        billingCycle = BillingCyclePricing.normalize(billingCycle);
        BillingCyclePricing.priceFor(version, billingCycle);

        // This legacy/admin path must still reject a duplicate purchase request.
        transitionService.validateDuplicatePurchase(ownerId, versionId);

        // ==================== CHECK FOR PENDING_PAYMENT SUBSCRIPTION ====================
        // If owner has a pending payment subscription, transition it to ACTIVE
        OwnerSubscription pendingSubscription = subscriptionRepository.findByOwnerAndStatus(ownerId, SubscriptionStatus.PENDING_PAYMENT)
                .orElse(null);
        
        if (pendingSubscription != null) {
            log.info("Pending payment subscription found - transitioning to ACTIVE - subscriptionId: {}, ownerId: {}",
                     pendingSubscription.getOwnerSubscriptionId(), ownerId);
            
            pendingSubscription = activateSubscription(pendingSubscription, version, pricePaid, billingCycle);
            log.info("Pending subscription activated after payment - subscriptionId: {}, ownerId: {}",
                     pendingSubscription.getOwnerSubscriptionId(), ownerId);

            // ==================== COPY FEATURES TO OWNER ====================
            entitlementService.replaceEntitlements(pendingSubscription, version);

            // ==================== INITIALIZE USAGE TRACKING ====================
            initializeFeatureUsage(pendingSubscription, version);

            // ==================== LOCK VERSION ====================
            version.setIsLocked(true);
            versionRepository.save(version);
            log.debug("Version locked after subscription activation - versionId: {}", versionId);

            // ==================== AUDIT LOGGING ====================
            auditService.logTransition(
                    pendingSubscription.getOwnerSubscriptionId(),
                    ownerId,
                    "ACTIVATED_AFTER_PAYMENT",
                    null,  // No previous version
                    versionId,
                    null,  // No previous price
                    pricePaid,
                    null,  // No pro-ration
                    "Payment received via gateway: " + paymentId,
                    "PAYMENT_GATEWAY"
            );

            return pendingSubscription;
        }

        // ==================== RENEW OR REACTIVATE EXISTING SUBSCRIPTION ====================
        OwnerSubscription existingSubscription = subscriptionRepository.findActiveByOwnerId(ownerId);
        
        if (existingSubscription != null) {
            existingSubscription = activateSubscription(existingSubscription, version, pricePaid, billingCycle);
            entitlementService.replaceEntitlements(existingSubscription, version);
            initializeFeatureUsage(existingSubscription, version);
            log.info("Subscription renewed or reactivated - subscriptionId: {}, ownerId: {}",
                     existingSubscription.getOwnerSubscriptionId(), ownerId);
            return existingSubscription;
        }

        // ==================== CREATE NEW SUBSCRIPTION ====================
        OwnerSubscription subscription = OwnerSubscription.builder()
                .owner(owner)
                .version(version)
                .billingCycle(billingCycle)
                .isActive(true)
                .build();

        subscription = activateSubscription(subscription, version, pricePaid, billingCycle);

        log.info("New subscription created via payment - subscriptionId: {}, ownerId: {}, versionId: {}",
                 subscription.getOwnerSubscriptionId(), ownerId, versionId);

        // ==================== COPY FEATURES TO OWNER ====================
        entitlementService.replaceEntitlements(subscription, version);

        // ==================== INITIALIZE USAGE TRACKING ====================
        initializeFeatureUsage(subscription, version);

        // ==================== LOCK VERSION ====================
        version.setIsLocked(true);
        versionRepository.save(version);
        log.debug("Version locked after subscription assignment - versionId: {}", versionId);

        // ==================== AUDIT LOGGING ====================
        auditService.logTransition(
                subscription.getOwnerSubscriptionId(),
                ownerId,
                "CREATED",
                null,  // No previous version
                versionId,
                null,  // No previous price
                pricePaid,
                null,  // No pro-ration
                "Payment received via gateway: " + paymentId,
                "PAYMENT_GATEWAY"
        );

        log.info("Subscription activated via payment - subscriptionId: {}, ownerId: {}, paymentId: {}",
                 subscription.getOwnerSubscriptionId(), ownerId, paymentId);

        return subscription;
    }

    /** Activate a new, pending, expired, or cancelled subscription after a confirmed payment. */
    private OwnerSubscription activateSubscription(
            OwnerSubscription subscription,
            SubscriptionPlanVersion version,
            BigDecimal pricePaid,
            String billingCycle
    ) {
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        billingCycle = BillingCyclePricing.normalize(billingCycle);
        BillingCyclePricing.priceFor(version, billingCycle);
        LocalDate nextRenewal = BillingCyclePricing.nextRenewalDate(today, billingCycle);

        subscription.setVersion(version);
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setPricePaid(pricePaid);
        subscription.setBillingCycle(billingCycle);
        subscription.setStartDate(now);
        subscription.setEndDate(BillingCyclePricing.endDate(now, billingCycle));
        subscription.setCurrentBillingPeriodStart(today);
        subscription.setCurrentBillingPeriodEnd(nextRenewal.minusDays(1));
        subscription.setNextRenewalDate(nextRenewal);
        subscription.setTrialStartedAt(null);
        subscription.setTrialEndsAt(null);
        subscription.setGracePeriodEndsAt(null);
        subscription.setSuspendedAt(null);
        subscription.setSuspendedReason(null);
        subscription.setAutoRenew(false);
        subscription.setIsActive(true);

        return subscriptionRepository.save(subscription);
    }

    /** Activate a free plan without creating a payment-gateway order. */
    public OwnerSubscription activateFreeSubscription(UUID ownerId, UUID versionId, String billingCycle) {
        SubscriptionPlanVersion version = versionRepository.findById(versionId)
                .orElseThrow(() -> new NotFoundException("Subscription version not found: " + versionId));
        if (BillingCyclePricing.priceFor(version, billingCycle).compareTo(BigDecimal.ZERO) != 0) {
            throw new IllegalArgumentException("Only free plans can be activated without payment");
        }

        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new NotFoundException("Owner not found: " + ownerId));
        OwnerSubscription subscription = subscriptionRepository.findByOwnerAndStatus(ownerId, SubscriptionStatus.PENDING_PAYMENT)
                .orElse(subscriptionRepository.findActiveByOwnerId(ownerId));

        if (subscription == null) {
            subscription = OwnerSubscription.builder().owner(owner).version(version).isActive(true).build();
        }

        subscription = activateSubscription(subscription, version, BigDecimal.ZERO, billingCycle);
        entitlementService.replaceEntitlements(subscription, version);
        // Free plans are indefinite and must not inherit the paid-plan billing expiry.
        subscription.setEndDate(null);
        subscription.setCurrentBillingPeriodStart(null);
        subscription.setCurrentBillingPeriodEnd(null);
        subscription.setNextRenewalDate(null);
        subscription.setAutoRenew(true);
        return subscriptionRepository.save(subscription);
    }

    /**
     * Initialize feature usage tracking
     * Creates OwnerFeatureUsage records for tracking consumption
     * 
     * This is currently a stub pending feature model finalization.
     * When implemented, this will:
     * 1. Fetch all OwnerSubscriptionFeature records for this subscription
     * 2. Create OwnerFeatureUsage entities with usage=0, limit from feature config
     */
    private void initializeFeatureUsage(OwnerSubscription subscription, SubscriptionPlanVersion version) {
        log.info("Initializing feature usage tracking - subscriptionId: {}, versionId: {}",
                 subscription.getOwnerSubscriptionId(), version.getVersionId());
        
        // TODO: Implement usage initialization when feature model is finalized
        // Step 1: List<OwnerSubscriptionFeature> features = ownerFeatureRepository.findBySubscription(subscription);
        // Step 2: For each feature, create OwnerFeatureUsage with currentUsage=0
        log.debug("Feature usage tracking pending - no usage records created at this time");
    }

    /**
     * Calculate end date based on billing cycle
     */
    private LocalDate calculateNextRenewalDate(LocalDate currentDate, String billingCycle) {
        return BillingCyclePricing.nextRenewalDate(currentDate, billingCycle);
    }

    /**
     * Handle subscription payment failure
     * Called when a subscription payment fails
     * 
     * @param ownerId - Owner UUID
     * @param versionId - Subscription plan version ID
     * @param reason - Failure reason
     */
    public void handleSubscriptionPaymentFailure(UUID ownerId, UUID versionId, String reason) {
        log.warn("Subscription payment failed - ownerId: {}, versionId: {}, reason: {}",
                 ownerId, versionId, reason);

        // Log the failure for audit purposes
        // In a real system, you might notify the owner or trigger retry logic
        OwnerSubscription subscription = subscriptionRepository.findActiveByOwnerId(ownerId);
        if (subscription != null) {
            // Could mark subscription as pending payment or trigger grace period
            log.info("Active subscription exists, may need follow-up - subscriptionId: {}",
                     subscription.getOwnerSubscriptionId());
        }
    }

    /**
     * Validate subscription payment request before processing
     * Checks for:
     * - Owner exists
     * - Version exists
     * - No duplicate purchase
     * - Valid pricing
     */
    public void validateSubscriptionPaymentRequest(
            UUID ownerId,
            UUID versionId,
            BigDecimal pricePaid
    ) {
        // Check owner exists
        userRepository.findById(ownerId)
                .orElseThrow(() -> new NotFoundException("Owner not found: " + ownerId));

        // Check version exists
        SubscriptionPlanVersion version = versionRepository.findById(versionId)
                .orElseThrow(() -> new NotFoundException("Subscription version not found: " + versionId));

        // Check duplicate purchase
        try {
            transitionService.validateDuplicatePurchase(ownerId, versionId);
        } catch (DuplicateSubscriptionException e) {
            throw new DuplicateSubscriptionException("Owner already has this subscription tier: " + e.getMessage());
        }

        // Validate price is reasonable (e.g., not zero or negative)
        if (pricePaid == null || pricePaid.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Invalid price paid: must be greater than zero");
        }

        log.debug("Subscription payment request validation passed - ownerId: {}, versionId: {}, price: {}",
                 ownerId, versionId, pricePaid);
    }

    /**
     * Get subscription by owner (for renewal checks)
     */
    public OwnerSubscription getSubscriptionByOwner(UUID ownerId) {
        return subscriptionRepository.findActiveByOwnerId(ownerId);
    }

    /**
     * Check if owner already has an active subscription
     */
    public boolean hasActiveSubscription(UUID ownerId) {
        return subscriptionRepository.findActiveByOwnerId(ownerId) != null;
    }

    /**
     * Create subscription payment order
     * Calculates amount based on billing cycle and version pricing
     */
    public com.krunity.HostelManagment.dto.CreateOrderResponse createSubscriptionPaymentOrder(
            UUID ownerId,
            UUID versionId,
            String billingCycle
    ) {
        log.info("Creating subscription payment order - ownerId: {}, versionId: {}, billingCycle: {}", 
                 ownerId, versionId, billingCycle);

        // Fetch version
        SubscriptionPlanVersion version = subscriptionPlanVersionRepository.findById(versionId)
                .orElseThrow(() -> new NotFoundException("Subscription plan version not found: " + versionId));

        // Calculate amount based on billing cycle
        long amountInRupees;
        amountInRupees = BillingCyclePricing.priceFor(version, billingCycle).longValue();

        log.debug("Calculated amount for subscription - amountInRupees: {}, billingCycle: {}", 
                  amountInRupees, billingCycle);

        // This method will be called by the controller/service layer which has access to PaymentService
        // The actual order creation is delegated to PaymentService.createSubscriptionPaymentOrder()
        // This is just a validation layer - the real implementation is in PaymentService
        return null;  // Will be implemented via PaymentService injection in controller
    }

    public boolean validSignature(String payload, String signature,String webhookSecret) {
        if (signature == null || signature.isBlank()) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            byte[] supplied = hexToBytes(signature);
            return MessageDigest.isEqual(expected, supplied);
        } catch (Exception exception) {
            log.error("Unable to validate Razorpay webhook signature", exception);
            return false;
        }
    }

    public byte[] hexToBytes(String value) {
        if (value.length() % 2 != 0) {
            return new byte[0];
        }
        byte[] result = new byte[value.length() / 2];
        for (int index = 0; index < value.length(); index += 2) {
            int high = Character.digit(value.charAt(index), 16);
            int low = Character.digit(value.charAt(index + 1), 16);
            if (high < 0 || low < 0) {
                return new byte[0];
            }
            result[index / 2] = (byte) ((high << 4) + low);
        }
        return result;
    }

}
