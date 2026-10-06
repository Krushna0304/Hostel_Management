package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.OwnerSubscriptionDto;
import com.krunity.HostelManagment.dto.SubscriptionTransitionDto;
import com.krunity.HostelManagment.dto.SubscriptionAuditDto;
import com.krunity.HostelManagment.dto.CreateSubscriptionPaymentOrderRequest;
import com.krunity.HostelManagment.dto.CreateOrderResponse;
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
import com.krunity.HostelManagment.model.SubscriptionPendingTransition;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.math.BigDecimal;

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

    public OwnerSubscriptionController(
            OwnerSubscriptionService subscriptionService,
            SubscriptionTransitionService transitionService,
            SubscriptionAuditTrailService auditService,
            SubscriptionPaymentService subscriptionPaymentService,
            PaymentService paymentService,
            SubscriptionPlanVersionRepository subscriptionPlanVersionRepository
    ) {
        this.subscriptionService = subscriptionService;
        this.transitionService = transitionService;
        this.auditService = auditService;
        this.subscriptionPaymentService = subscriptionPaymentService;
        this.paymentService = paymentService;
        this.subscriptionPlanVersionRepository = subscriptionPlanVersionRepository;
    }

    /**
     * Get current subscription details for logged-in owner
     * GET /api/owner/subscription/current
     */
    @GetMapping("/current")
    public ResponseEntity<Map<String, Object>> getCurrentSubscription() {
        log.info("Get current subscription request");

        UUID ownerId = ApplicationContext.getUser().getUserId();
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
    public ResponseEntity<Map<String, Object>> upgradeSubscription(
            @RequestBody SubscriptionTransitionDto.UpgradeRequest request
    ) {
        log.info("Upgrade subscription request - targetVersionId: {}", request.getTargetVersionId());

        UUID ownerId = ApplicationContext.getUser().getUserId();

        try {
            SubscriptionTransitionService.UpgradeResult result = transitionService.processUpgrade(
                    ownerId,
                    request.getTargetVersionId(),
                    request.getReason()
            );

            SubscriptionTransitionDto.UpgradeResponse response = SubscriptionTransitionDto.UpgradeResponse.builder()
                    .success(true)
                    .subscriptionId(result.getSubscriptionId())
                    .fromVersionId(result.getFromVersionId())
                    .toVersionId(result.getToVersionId())
                    .chargeAmount(result.getChargeAmount())
                    .appliedAt(result.getAppliedAt())
                    .message("Subscription upgraded successfully. Charge: " + result.getChargeAmount())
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

    /**
     * Request subscription downgrade to lower tier (scheduled for next cycle)
     * POST /api/owner/subscription/downgrade
     */
    @PostMapping("/downgrade")
    public ResponseEntity<Map<String, Object>> downgradeSubscription(
            @RequestBody SubscriptionTransitionDto.DowngradeRequest request
    ) {
        log.info("Downgrade subscription request - targetVersionId: {}", request.getTargetVersionId());

        UUID ownerId = ApplicationContext.getUser().getUserId();

        try {
            SubscriptionTransitionService.PendDowngradeResult result = transitionService.pendDowngrade(
                    ownerId,
                    request.getTargetVersionId(),
                    request.getReason()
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

    /**
     * List pending subscription transitions
     * GET /api/owner/subscription/pending-transitions
     */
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
            transitionService.cancelPendingDowngrade(transitionId);

            SubscriptionTransitionDto.CancelPendingResponse response = SubscriptionTransitionDto.CancelPendingResponse.builder()
                    .success(true)
                    .transitionId(transitionId)
                    .cancelledAt(LocalDateTime.now())
                    .message("Pending downgrade cancelled successfully")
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

            // Calculate amount based on billing cycle
            long amountInRupees;
            if ("ANNUAL".equalsIgnoreCase(request.getBillingCycle()) && version.getPriceAnnually() != null) {
                amountInRupees = version.getPriceAnnually().longValue();
            } else {
                amountInRupees = version.getPriceMonthly().longValue();
            }

            log.debug("Calculated subscription payment amount - amountInRupees: {}, billingCycle: {}", 
                      amountInRupees, request.getBillingCycle());

            // Create order via PaymentService (not SubscriptionPaymentService)
            CreateOrderResponse orderResponse = paymentService.createSubscriptionPaymentOrder(
                    amountInRupees,
                    "INR",
                    ownerId,
                    request.getVersionId()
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

        try {
            VerifyPaymentResponse verifyResponse = paymentService.verifySubscriptionPayment(request, ownerId);

            // If verification succeeded, activate the subscription
            if (verifyResponse.isVerified()) {
                log.info("Payment verified successfully, activating subscription - ownerId: {}, versionId: {}, paymentId: {}", 
                         ownerId, request.getVersionId(), request.getPaymentId());

                // Fetch version to get pricing for audit trail
                com.krunity.HostelManagment.model.SubscriptionPlanVersion version = 
                    subscriptionPlanVersionRepository.findById(request.getVersionId())
                        .orElseThrow(() -> new NotFoundException(
                            "Subscription plan version not found: " + request.getVersionId()));

                // Calculate price paid based on billing cycle
                BigDecimal pricePaid;
                if ("ANNUAL".equalsIgnoreCase(request.getBillingCycle()) && version.getPriceAnnually() != null) {
                    pricePaid = version.getPriceAnnually();
                } else {
                    pricePaid = version.getPriceMonthly();
                }

                // Activate the subscription
                subscriptionPaymentService.handleSubscriptionPaymentSuccess(
                        ownerId,
                        request.getVersionId(),
                        pricePaid,
                        request.getBillingCycle(),
                        request.getPaymentId()
                );

                log.info("Subscription activated after payment verification - ownerId: {}, versionId: {}", 
                         ownerId, request.getVersionId());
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
}
