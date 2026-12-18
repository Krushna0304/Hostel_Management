package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.dto.OwnerSubscriptionDto;
import com.krunity.HostelManagment.dto.SubscriptionTransitionDto;
import com.krunity.HostelManagment.dto.SubscriptionAuditDto;
import com.krunity.HostelManagment.dto.CreateSubscriptionPaymentOrderRequest;
import com.krunity.HostelManagment.dto.CreateOrderResponse;
import com.krunity.HostelManagment.dto.RecordSubscriptionPaymentFailureRequest;
import com.krunity.HostelManagment.dto.VerifySubscriptionPaymentRequest;
import com.krunity.HostelManagment.dto.VerifyPaymentResponse;
import com.krunity.HostelManagment.util.ApplicationContext;
import com.krunity.HostelManagment.repository.SubscriptionPlanVersionRepository;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.service.OwnerSubscriptionService;
import com.krunity.HostelManagment.service.SubscriptionTransitionService;
import com.krunity.HostelManagment.service.SubscriptionAuditTrailService;
import com.krunity.HostelManagment.service.SubscriptionPaymentService;
import com.krunity.HostelManagment.service.PaymentService;
import com.krunity.HostelManagment.service.SubscriptionService;
import com.krunity.HostelManagment.service.BillingCyclePricing;
import com.krunity.HostelManagment.service.AutoRenewalService;
import com.krunity.HostelManagment.dto.AutoRenewDtos;
import com.krunity.HostelManagment.enums.SubscriptionAccessResult;
import com.krunity.HostelManagment.exception.UnauthorizedException;

import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Owner Subscription Controller
 * REST endpoints for owners to view and manage their subscription
 * All endpoints require OWNER role
 */
@RestController
@RequestMapping("/api/owner/subscription")
@Slf4j
@PreAuthorize("hasRole('OWNER')")
public class OwnerSubscriptionController {

    private final OwnerSubscriptionService subscriptionService;
    private final SubscriptionTransitionService transitionService;
    private final SubscriptionAuditTrailService auditService;
    private final SubscriptionPaymentService subscriptionPaymentService;
    private final PaymentService paymentService;
    private final SubscriptionPlanVersionRepository subscriptionPlanVersionRepository;
    private final SubscriptionService subscriptionAccessService;
    private final AutoRenewalService autoRenewalService;

    public OwnerSubscriptionController(
            OwnerSubscriptionService subscriptionService,
            SubscriptionTransitionService transitionService,
            SubscriptionAuditTrailService auditService,
            SubscriptionPaymentService subscriptionPaymentService,
            PaymentService paymentService,
            SubscriptionPlanVersionRepository subscriptionPlanVersionRepository,
            SubscriptionService subscriptionAccessService,
            AutoRenewalService autoRenewalService
    ) {
        this.subscriptionService = subscriptionService;
        this.transitionService = transitionService;
        this.auditService = auditService;
        this.subscriptionPaymentService = subscriptionPaymentService;
        this.paymentService = paymentService;
        this.subscriptionPlanVersionRepository = subscriptionPlanVersionRepository;
        this.subscriptionAccessService = subscriptionAccessService;
        this.autoRenewalService = autoRenewalService;
    }

    /**
     * Get current subscription details for logged-in owner
     * GET /api/owner/subscription/current
     */
    @GetMapping("/current")
    public ResponseEntity<Map<String, Object>> getCurrentSubscription() {
        log.info("Get current subscription request");

        UUID ownerId = ApplicationContext.getUser().getUserId();
        ensurePurchaseAllowed(ownerId);
        log.debug("Fetching subscription for owner: {}", ownerId);
        
        OwnerSubscriptionDto.CurrentSubscription subscription = subscriptionService.getCurrentSubscription(ownerId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", subscription);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    /**
     * Get subscription summary (quick overview)
     * GET /api/owner/subscription/summary
     */
    @GetMapping("/summary")
    public ResponseEntity<Map<String, Object>> getSubscriptionSummary() {
        log.info("Get subscription summary request");

        UUID ownerId = ApplicationContext.getUser().getUserId();
        log.debug("Fetching subscription summary for owner: {}", ownerId);
        
        OwnerSubscriptionDto.SubscriptionSummary summary = subscriptionService.getSubscriptionSummary(ownerId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", summary);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    /** Starts Razorpay mandate checkout. The setting changes only after checkout is signed and confirmed. */


    //Auto Renewal Endpoints
    @PostMapping("/auto-renew/enable")
    public ResponseEntity<Map<String, Object>> beginAutoRenewal() {
        UUID ownerId = ApplicationContext.getUser().getUserId();
        transitionService.ensureNoFuturePendingTransitions(ownerId);
        AutoRenewDtos.CheckoutResponse checkout = autoRenewalService.beginEnable(ownerId);
        return ResponseEntity.ok(Map.of("success", true, "data", checkout, "timestamp", LocalDateTime.now()));
    }

    @PostMapping("/auto-renew/authorize")
    public ResponseEntity<Map<String, Object>> authorizeAutoRenewal(
            @Valid @RequestBody AutoRenewDtos.AuthorizeRequest request
    ) {
        autoRenewalService.confirmEnable(ApplicationContext.getUser().getUserId(), request);
        return ResponseEntity.ok(Map.of("success", true, "timestamp", LocalDateTime.now()));
    }

    /** Disables future provider debits while preserving service through the already-paid period. */
    @PostMapping("/auto-renew/disable")
    public ResponseEntity<Map<String, Object>> disableAutoRenewal() {
        AutoRenewDtos.DisableResponse result = autoRenewalService.disable(ApplicationContext.getUser().getUserId());
        return ResponseEntity.ok(Map.of("success", true, "data", result, "timestamp", LocalDateTime.now()));
    }

    /**
     * Get subscription features
     * GET /api/owner/subscription/features
     */
    @GetMapping("/features")
    public ResponseEntity<Map<String, Object>> getSubscriptionFeatures() {
        log.info("Get subscription features request");

        UUID ownerId = ApplicationContext.getUser().getUserId();
        
        var features = subscriptionService.getSubscriptionFeatures(
                subscriptionService.getActiveSubscription(ownerId).getOwnerSubscriptionId()
        );

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", features);
        result.put("count", features.size());
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    // ==================== TRANSITION ENDPOINTS ====================

    /**
     * Initiate subscription upgrade to higher tier
     * POST /api/owner/subscription/upgrade
     */
    @PostMapping("/upgrade")
    @Transactional
    public ResponseEntity<Map<String, Object>> upgradeSubscription(
            @Valid @RequestBody SubscriptionTransitionDto.UpgradeRequest request
    ) {
        log.info("Upgrade subscription request - targetVersionId: {}", request.getTargetVersionId());

        UUID ownerId = ApplicationContext.getUser().getUserId();
        ensureUpgradeAllowed(ownerId);
        autoRenewalService.ensureNoRenewMandate(ownerId);
        subscriptionAccessService.ensureNoFutureConfirmedTransitionExist(ownerId);

        try {
            SubscriptionTransitionService.UpgradeResult result = transitionService.beginUpgrade(
                    ownerId,
                    request.getTargetVersionId(),
                    request.getReason()
            );

            Optional<SubscriptionPayment> existingPayment =
                    subscriptionPaymentService.findOpenUpgradePaymentAttempt(ownerId, result.getPendingTransitionId());
            long amountInPaise;
            CreateOrderResponse order;
            if (existingPayment.isPresent()) {
                SubscriptionPayment payment = existingPayment.get();
                amountInPaise = payment.getAmount().movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
                order = paymentService.resumeSubscriptionPaymentOrder(payment.getProviderOrderId(), amountInPaise,
                        payment.getCurrency(), "SUBU-" + result.getPendingTransitionId().toString().replace("-", ""));
            } else {
                amountInPaise = result.getChargeAmount().movePointRight(2)
                        .setScale(0, RoundingMode.HALF_UP).longValueExact();
                order = paymentService.createSubscriptionPaymentOrderInPaise(
                        amountInPaise, "INR", ownerId, request.getTargetVersionId(), result.getPendingTransitionId());
                subscriptionPaymentService.createUpgradePaymentAttempt(
                        ownerId, result.getSubscriptionId(), request.getTargetVersionId(),
                        subscriptionService.getCurrentSubscription(ownerId).getBillingCycle(),
                        BigDecimal.valueOf(amountInPaise, 2), order.getOrderId(), order.getProvider(), result.getPendingTransitionId());
            }

            SubscriptionTransitionDto.UpgradeResponse response = SubscriptionTransitionDto.UpgradeResponse.builder()
                    .success(true)
                    .subscriptionId(result.getSubscriptionId())
                    .fromVersionId(result.getFromVersionId())
                    .toVersionId(result.getToVersionId())
                    .pendingTransitionId(result.getPendingTransitionId())
                    .chargeAmount(BigDecimal.valueOf(amountInPaise, 2))
                    .paymentOrder(order)
                    .message("Complete payment to upgrade your subscription.")
                    .build();

            Map<String, Object> result_map = new LinkedHashMap<>();
            result_map.put("success", true);
            result_map.put("data", response);
            result_map.put("timestamp", LocalDateTime.now());

            return ResponseEntity.ok(result_map);
        } catch (Exception e) {
            log.error("Upgrade failed: {}", e.getMessage(), e);
            throw e;
        }
    }

    /** Returns an exact, server-calculated upgrade quote before an order is created. */
    @GetMapping("/upgrade/quote")
    public ResponseEntity<Map<String, Object>> getUpgradeQuote(@RequestParam UUID targetVersionId) {
        UUID ownerId = ApplicationContext.getUser().getUserId();
        ensureUpgradeAllowed(ownerId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", transitionService.quoteUpgrade(ownerId, targetVersionId));
        result.put("timestamp", LocalDateTime.now());
        return ResponseEntity.ok(result);
    }

    /** Schedules a billing-cycle change for the next renewal; legacy pending payments can still resume. */
    @PostMapping("/billing-cycle-change")
    @Transactional
    public ResponseEntity<Map<String, Object>> changeBillingCycle(
            @Valid @RequestBody SubscriptionTransitionDto.BillingCycleChangeRequest request) {
        UUID ownerId = ApplicationContext.getUser().getUserId();
        ensurePurchaseAllowed(ownerId);
        autoRenewalService.ensureNoRenewMandate(ownerId);
        subscriptionAccessService.ensureNoFutureConfirmedTransitionExist(ownerId);

        SubscriptionTransitionService.BillingCycleChangeResult change = transitionService.beginBillingCycleChange(ownerId,
                request.getTargetBillingCycle(), request.getPendingResolution());
        if (!change.isPaymentRequired()) {
            SubscriptionTransitionDto.BillingCycleChangeResponse response = SubscriptionTransitionDto.BillingCycleChangeResponse.builder()
                    .pendingTransitionId(change.getPendingTransitionId()).fromBillingCycle(change.getFromBillingCycle())
                    .toVersionId(change.getToVersionId()).toBillingCycle(change.getToBillingCycle()).scheduledDate(change.getScheduledDate())
                    .chargeAmount(change.getChargeAmount())
                    .message("Billing-cycle change scheduled for the next renewal.").build();
            return ResponseEntity.ok(Map.of("success", true, "data", response, "timestamp", LocalDateTime.now()));
        }
        var existing = subscriptionPaymentService.findOpenBillingCycleChangePaymentAttempt(ownerId, change.getPendingTransitionId());
        long amountInPaise;
        CreateOrderResponse order;
        if (existing.isPresent()) {
            var payment = existing.get();
            amountInPaise = payment.getAmount().movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
            order = paymentService.resumeSubscriptionPaymentOrder(payment.getProviderOrderId(), amountInPaise,
                    payment.getCurrency(), "SUBC-" + change.getPendingTransitionId().toString().replace("-", ""));
        } else {
            amountInPaise = change.getChargeAmount().movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
            order = paymentService.createSubscriptionPaymentOrderInPaise(amountInPaise, "INR", ownerId,
                    change.getToVersionId(), change.getPendingTransitionId());
            subscriptionPaymentService.createBillingCycleChangePaymentAttempt(ownerId, change.getSubscriptionId(), change.getToVersionId(), change.getToBillingCycle(),
                    BigDecimal.valueOf(amountInPaise, 2), order.getOrderId(), order.getProvider(), change.getPendingTransitionId());
        }
        SubscriptionTransitionDto.BillingCycleChangeResponse response = SubscriptionTransitionDto.BillingCycleChangeResponse.builder()
                .pendingTransitionId(change.getPendingTransitionId()).fromBillingCycle(change.getFromBillingCycle())
                .toVersionId(change.getToVersionId()).toBillingCycle(change.getToBillingCycle()).scheduledDate(change.getScheduledDate())
                .chargeAmount(BigDecimal.valueOf(amountInPaise, 2)).paymentOrder(order)
                .message("Complete payment to schedule the billing-cycle change.").build();
        return ResponseEntity.ok(Map.of("success", true, "data", response, "timestamp", LocalDateTime.now()));
    }

    /**
     * Request subscription downgrade to lower tier (scheduled for next cycle)
     * POST /api/owner/subscription/downgrade
     */
    @PostMapping("/downgrade")
    public ResponseEntity<Map<String, Object>> downgradeSubscription(
            @Valid @RequestBody SubscriptionTransitionDto.DowngradeRequest request
    ) {
        log.info("Downgrade subscription request - targetVersionId: {}", request.getTargetVersionId());

        UUID ownerId = ApplicationContext.getUser().getUserId();
        autoRenewalService.ensureNoRenewMandate(ownerId);
        subscriptionAccessService.ensureNoFutureConfirmedTransitionExist(ownerId);

        try {
            SubscriptionTransitionService.PendDowngradeResult result = transitionService.pendDowngrade(
                    ownerId,
                    request.getTargetVersionId(),
                    request.getReason(), request.getPendingResolution()
            );

            SubscriptionTransitionDto.DowngradeResponse response = SubscriptionTransitionDto.DowngradeResponse.builder()
                    .success(true)
                    .pendingTransitionId(result.getPendingTransitionId())
                    .fromVersionId(result.getFromVersionId())
                    .toVersionId(result.getToVersionId())
                    .scheduledDate(result.getScheduledDate())
                    .createdAt(result.getCreatedAt())
                    .message("Downgrade scheduled for " + result.getScheduledDate())
                    .build();

            Map<String, Object> result_map = new LinkedHashMap<>();
            result_map.put("success", true);
            result_map.put("data", response);
            result_map.put("timestamp", LocalDateTime.now());

            return ResponseEntity.ok(result_map);
        } catch (Exception e) {
            log.error("Downgrade failed: {}", e.getMessage(), e);
            throw e;
        }
    }

    /** Supplies server-calculated replacement and combination choices before a scheduled change is replaced. */
    @PostMapping("/transition-preview")
    public ResponseEntity<Map<String, Object>> previewTransition(
            @Valid @RequestBody SubscriptionTransitionDto.TransitionPreviewRequest request) {
        UUID ownerId = ApplicationContext.getUser().getUserId();
        return ResponseEntity.ok(Map.of("success", true,
                "data", transitionService.previewScheduledChange(ownerId, request), "timestamp", LocalDateTime.now()));
    }

    /**
     * List pending subscription transitions
     * GET /api/owner/subscription/pending-transitions
     */
    @Transactional(readOnly = true)
    @GetMapping("/pending-transitions")
    public ResponseEntity<Map<String, Object>> getPendingTransitions() {
        log.info("Get pending transitions request");

        UUID ownerId = ApplicationContext.getUser().getUserId();
        
        List<SubscriptionPendingTransition> pending = subscriptionService.getPendingTransitions(ownerId);
        
        List<SubscriptionTransitionDto.PendingTransitionDto> pendingDtos = pending.stream()
                .map(p -> SubscriptionTransitionDto.PendingTransitionDto.builder()
                        .transitionId(p.getTransitionId())
                        .transitionType(p.getTransitionType())
                        .fromVersionId(p.getFromVersion().getVersionId())
                        .toVersionId(p.getToVersion().getVersionId())
                        .fromPlanName(p.getFromVersion().getPlan().getPlanName())
                        .toPlanName(p.getToVersion().getPlan().getPlanName())
                        .scheduledDate(p.getScheduledDate())
                        .status(p.getStatus())
                        .reason(p.getReason())
                        .fromBillingCycle(p.getFromBillingCycle())
                        .toBillingCycle(p.getToBillingCycle())
                        .chargeAmount(p.getChargeAmount())
                        .isConfirmed(p.getIsConfirmed())
                        .createdAt(p.getCreatedAt())
                        .build())
                .collect(Collectors.toList());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", pendingDtos);
        result.put("count", pendingDtos.size());
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    /**
     * Starts or resumes checkout for a scheduled downgrade/billing-cycle change.
     * The transition itself stays pending and is applied only by the renewal cron after payment verification.
     * POST /api/owner/subscription/pendingTransition/confirm/{transitionId}
     */
    @PostMapping("/pendingTransition/confirm/{transitionId}")
    @Transactional
    public ResponseEntity<Map<String, Object>> confirmPendingTransition(@PathVariable UUID transitionId) {
        UUID ownerId = ApplicationContext.getUser().getUserId();
        autoRenewalService.ensureNoRenewMandate(ownerId);
        SubscriptionTransitionService.ConfirmPendingTransitionResult transition =
                transitionService.beginFutureTransitionConfirmation(ownerId, transitionId);

        Optional<SubscriptionPayment> existing = subscriptionPaymentService
                .findOpenFutureTransitionPaymentAttempt(ownerId, transitionId);
        long amountInPaise;
        CreateOrderResponse order;
        if (existing.isPresent()) {
            SubscriptionPayment payment = existing.get();
            amountInPaise = payment.getAmount().movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
            order = paymentService.resumeSubscriptionPaymentOrder(payment.getProviderOrderId(), amountInPaise,
                    payment.getCurrency(), "SUBF-" + transitionId.toString().replace("-", ""));
        } else {
            amountInPaise = transition.getChargeAmount().movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
            order = paymentService.createSubscriptionPaymentOrderInPaise(amountInPaise, "INR", ownerId,
                    transition.getToVersionId(), transitionId);
            subscriptionPaymentService.createFutureTransitionPaymentAttempt(ownerId, transition.getSubscriptionId(),
                    transition.getToVersionId(), transition.getBillingCycle(), BigDecimal.valueOf(amountInPaise, 2),
                    order.getOrderId(), order.getProvider(), transitionId);
        }

        SubscriptionTransitionDto.ConfirmPendingTransitionResponse response =
                SubscriptionTransitionDto.ConfirmPendingTransitionResponse.builder()
                        .transitionId(transitionId).toVersionId(transition.getToVersionId())
                        .billingCycle(transition.getBillingCycle()).chargeAmount(BigDecimal.valueOf(amountInPaise, 2))
                        .paymentOrder(order).message("Complete payment to lock this change for the next renewal.").build();
        return ResponseEntity.ok(Map.of("success", true, "data", response, "timestamp", LocalDateTime.now()));
    }

    /**
     * Cancel pending downgrade
     * DELETE /api/owner/subscription/pending-transitions/{transitionId}
     */
    @DeleteMapping("/pending-transitions/{transitionId}")
    public ResponseEntity<Map<String, Object>> cancelPendingDowngrade(
            @PathVariable UUID transitionId,
            @RequestBody(required = false) SubscriptionTransitionDto.CancelPendingRequest request
    ) {
        log.info("Cancel pending transition request - transitionId: {}", transitionId);

        String reason = request != null ? request.getReason() : "Cancelled by owner";

        try {
            transitionService.cancelPendingDowngrade(ApplicationContext.getUser().getUserId(), transitionId, reason);

            SubscriptionTransitionDto.CancelPendingResponse response = SubscriptionTransitionDto.CancelPendingResponse.builder()
                    .success(true)
                    .transitionId(transitionId)
                    .cancelledAt(LocalDateTime.now())
                    .message("Pending subscription change cancelled successfully")
                    .build();

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("data", response);
            result.put("timestamp", LocalDateTime.now());

            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("Cancellation failed: {}", e.getMessage(), e);
            throw e;
        }
    }

    /** Lists only current, active versions that are valid upgrades or downgrades for this owner. */
    @GetMapping("/change-options")
    public ResponseEntity<Map<String, Object>> getChangeOptions(@RequestParam String type) {
        UUID ownerId = ApplicationContext.getUser().getUserId();
        ensurePurchaseAllowed(ownerId);
        SubscriptionTransitionService.ChangeOptionsResult changeOptions = transitionService.getChangeOptions(ownerId, type);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", changeOptions.options());
        result.put("count", changeOptions.options().size());
        result.put("actionAvailable", changeOptions.actionAvailable());
        if (changeOptions.message() != null) result.put("message", changeOptions.message());
        return ResponseEntity.ok(result);
    }

    /**
     * Get feature usage for owner's subscription
     * Shows current usage vs limits for each feature
     * GET /api/owner/subscription/usage
     */
    @GetMapping("/usage")
    public ResponseEntity<Map<String, Object>> getFeatureUsage() {
        log.info("Get feature usage request");

        UUID ownerId = ApplicationContext.getUser().getUserId();
        log.debug("Fetching feature usage for owner: {}", ownerId);

        OwnerSubscriptionDto.FeatureUsageResponse usageResponse = subscriptionService.getFeatureUsage(ownerId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", usageResponse);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    /**
     * Get audit trail / transition history for owner's subscription
     * GET /api/owner/subscription/audit-trail?page=0&pageSize=20
     */
    @GetMapping("/audit-trail")
    public ResponseEntity<Map<String, Object>> getAuditTrail(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        log.info("Get audit trail request - page: {}, pageSize: {}", page, pageSize);

        UUID ownerId = ApplicationContext.getUser().getUserId();
        
        Page<com.krunity.HostelManagment.model.SubscriptionAuditTrail> auditPage = auditService.getOwnerAuditTrail(
                ownerId,
                PageRequest.of(page, pageSize)
        );

        List<SubscriptionAuditDto.AuditEventDto> events = auditPage.getContent().stream()
                .map(audit -> SubscriptionAuditDto.AuditEventDto.builder()
                        .auditId(audit.getAuditId())
                        .subscriptionId(audit.getOwnerSubscription().getOwnerSubscriptionId())
                        .ownerId(ownerId)
                        .ownerName(audit.getOwner().getUsername())
                        .transitionType(audit.getTransitionType())
                        .fromPlanName(audit.getFromVersion() != null ? audit.getFromVersion().getPlan().getPlanName() : null)
                        .toPlanName(audit.getToVersion().getPlan().getPlanName())
                        .fromPrice(audit.getFromPrice())
                        .toPrice(audit.getToPrice())
                        .proratedAmount(audit.getProratedAmount())
                        .reason(audit.getReason())
                        .actor(audit.getActor())
                        .timestamp(audit.getCreatedAt())
                        .build())
                .collect(Collectors.toList());

        SubscriptionAuditDto.AuditTrailResponse auditResponse = SubscriptionAuditDto.AuditTrailResponse.builder()
                .events(events)
                .totalElements(Math.toIntExact(auditPage.getTotalElements()))
                .totalPages(auditPage.getTotalPages())
                .currentPage(page)
                .pageSize(pageSize)
                .hasNextPage(auditPage.hasNext())
                .hasPreviousPage(auditPage.hasPrevious())
                .build();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", auditResponse);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    /**
     * Create payment order for subscription purchase
     * POST /api/owner/subscription/create-payment-order
     * Requires: OWNER role
     */
    @PostMapping("/create-payment-order")
    public ResponseEntity<Map<String, Object>> createPaymentOrder(
            @Valid @RequestBody CreateSubscriptionPaymentOrderRequest request
    ) {
        log.info("Create subscription payment order request - versionId: {}, billingCycle: {}", 
                 request.getVersionId(), request.getBillingCycle());

        UUID ownerId = ApplicationContext.getUser().getUserId();

        try {
            // Fetch version to determine pricing
            com.krunity.HostelManagment.model.SubscriptionPlanVersion version = 
                subscriptionPlanVersionRepository.findById(request.getVersionId())
                    .orElseThrow(() -> new NotFoundException(
                        "Subscription plan version not found: " + request.getVersionId()));

            long amountInRupees = BillingCyclePricing.priceFor(version, request.getBillingCycle()).longValue();

            log.debug("Calculated subscription payment amount - amountInRupees: {}, billingCycle: {}", 
                      amountInRupees, request.getBillingCycle());

            // Create order via PaymentService (not SubscriptionPaymentService)
            CreateOrderResponse orderResponse = paymentService.createSubscriptionPaymentOrder(
                    amountInRupees,
                    "INR",
                    ownerId,
                    request.getVersionId()
            );
            subscriptionPaymentService.createPaymentAttempt(
                    ownerId,
                    request.getVersionId(),
                    request.getBillingCycle(),
                    BigDecimal.valueOf(amountInRupees),
                    orderResponse.getOrderId(),
                    orderResponse.getProvider()
            );

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("data", orderResponse);
            result.put("timestamp", LocalDateTime.now());

            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("Failed to create payment order: {}", e.getMessage(), e);
            throw e;
        }
    }

    /**
     * Activate a free plan for an owner recovering from an expired, cancelled,
     * or missing subscription. Paid plans must use the verified checkout flow.
     */
    @PostMapping("/activate-free")
    public ResponseEntity<Map<String, Object>> activateFreePlan(
            @Valid @RequestBody CreateSubscriptionPaymentOrderRequest request
    ) {
        UUID ownerId = ApplicationContext.getUser().getUserId();
        ensurePurchaseAllowed(ownerId);
        var subscription = subscriptionPaymentService.activateFreeSubscription(
                ownerId, request.getVersionId(), request.getBillingCycle());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", subscription.getOwnerSubscriptionId());
        result.put("timestamp", LocalDateTime.now());
        return ResponseEntity.ok(result);
    }

    /**
     * Verify subscription payment after checkout
     * POST /api/owner/subscription/verify-payment
     * Requires: OWNER role
     */
    @PostMapping("/verify-payment")
    public ResponseEntity<Map<String, Object>> verifyPayment(
            @Valid @RequestBody VerifySubscriptionPaymentRequest request
    ) {
        log.info("Verify subscription payment request - orderId: {}, versionId: {}", 
                 request.getOrderId(), request.getVersionId());

        UUID ownerId = ApplicationContext.getUser().getUserId();
        ensurePurchaseAllowed(ownerId);

        try {
            VerifyPaymentResponse verifyResponse = paymentService.verifySubscriptionPayment(request, ownerId);

            // Activate only the locally recorded order after its gateway signature is verified.
            if (verifyResponse.isVerified()) {
                log.info("Payment verified successfully, activating subscription - ownerId: {}, versionId: {}, paymentId: {}", 
                         ownerId, request.getVersionId(), request.getPaymentId());

                subscriptionPaymentService.completePayment(
                        ownerId,
                        request.getVersionId(),
                        request.getBillingCycle(),
                        request.getOrderId(),
                        request.getPaymentId()
                );

                log.info("Subscription activated after payment verification - ownerId: {}, versionId: {}", 
                         ownerId, request.getVersionId());
            } else {
                subscriptionPaymentService.recordPaymentFailure(ownerId, request.getOrderId(), verifyResponse.getMessage(), null);
            }

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", verifyResponse.isVerified());
            result.put("data", verifyResponse);
            result.put("timestamp", LocalDateTime.now());

            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("Payment verification failed: {}", e.getMessage(), e);
            throw e;
        }
    }

    /** Records a checkout failure against the existing provider order. */
    @PostMapping("/payment-failed")
    public ResponseEntity<Map<String, Object>> recordPaymentFailure(
            @Valid @RequestBody RecordSubscriptionPaymentFailureRequest request
    ) {
        UUID ownerId = ApplicationContext.getUser().getUserId();
        ensurePurchaseAllowed(ownerId);
        subscriptionPaymentService.recordPaymentFailure(ownerId, request.getOrderId(), request.getReason(), request.getPaymentId());
        return ResponseEntity.ok(Map.of("success", true, "timestamp", LocalDateTime.now()));
    }

    @GetMapping("/payments")
    public ResponseEntity<Map<String, Object>> getPaymentHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        UUID ownerId = ApplicationContext.getUser().getUserId();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", subscriptionPaymentService.getPaymentHistory(ownerId, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100))));
        return ResponseEntity.ok(result);
    }

    @GetMapping("/invoices")
    public ResponseEntity<Map<String, Object>> getInvoices(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        UUID ownerId = ApplicationContext.getUser().getUserId();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", subscriptionPaymentService.getInvoices(ownerId, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100))));
        return ResponseEntity.ok(result);
    }

    /** A downloadable receipt until a PDF rendering service is introduced. */
    @GetMapping("/invoices/{invoiceId}/download")
    public ResponseEntity<String> downloadInvoice(@PathVariable UUID invoiceId) {
        String receipt = subscriptionPaymentService.getInvoiceReceipt(ApplicationContext.getUser().getUserId(), invoiceId);
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_PLAIN)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=subscription-receipt-" + invoiceId + ".txt")
                .body(receipt);
    }

    private void ensurePurchaseAllowed(UUID ownerId) {
        if (subscriptionAccessService.checkAccess(ownerId).result() == SubscriptionAccessResult.SUSPENDED) {
            throw new UnauthorizedException("Your subscription is suspended. Please contact support for assistance.");
        }
    }


    private void ensureUpgradeAllowed(UUID  ownerId) {
     if(!subscriptionAccessService.ensureUpgradeAllowed(ownerId).allowed()) {
            throw new UnauthorizedException("You Have no Active subscription to Upgrade. Please contact support for assistance.");
     }
    }
}
