package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.model.OwnerSubscription;
import com.krunity.HostelManagment.service.SubscriptionPaymentService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Subscription Payment Controller
 * Handles payment gateway callbacks for subscription payments
 * Triggers subscription creation/renewal when payments succeed
 * 
 * Endpoints:
 * - POST /api/subscriptions/payment/success - Payment success callback
 * - POST /api/subscriptions/payment/failure - Payment failure callback
 * - GET /api/subscriptions/payment/validate - Validate subscription payment request
 */
@RestController
@RequestMapping("/api/subscriptions/payment")
@Slf4j
@PreAuthorize("hasRole('ADMIN')")
public class SubscriptionPaymentController {

    private final SubscriptionPaymentService paymentService;

    public SubscriptionPaymentController(SubscriptionPaymentService paymentService) {
        this.paymentService = paymentService;
    }

    /**
     * Handle successful subscription payment from gateway
     * Called by payment gateway webhook on successful transaction
     * 
     * Request body:
     * {
     *   "ownerId": "uuid",
     *   "versionId": "uuid",
     *   "pricePaid": 999.99,
     *   "billingCycle": "MONTHLY",
     *   "paymentId": "razorpay_order_xxx"
     * }
     */
    @PostMapping("/success")
    public ResponseEntity<Map<String, Object>> handlePaymentSuccess(
            @RequestParam UUID ownerId,
            @RequestParam UUID versionId,
            @RequestParam BigDecimal pricePaid,
            @RequestParam(required = false, defaultValue = "MONTHLY") String billingCycle,
            @RequestParam(required = false) String paymentId
    ) {
        log.info("Received subscription payment success callback - ownerId: {}, versionId: {}, paymentId: {}",
                 ownerId, versionId, paymentId);

        try {
            // Validate request
            paymentService.validateSubscriptionPaymentRequest(ownerId, versionId, pricePaid);

            // Process payment
            OwnerSubscription subscription = paymentService.handleSubscriptionPaymentSuccess(
                    ownerId,
                    versionId,
                    pricePaid,
                    billingCycle,
                    paymentId != null ? paymentId : "MANUAL"
            );

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Subscription activated successfully");
            response.put("subscriptionId", subscription.getOwnerSubscriptionId());
            response.put("ownerId", ownerId);
            response.put("status", subscription.getStatus());
            response.put("nextRenewalDate", subscription.getNextRenewalDate());

            log.info("Subscription payment processed successfully - subscriptionId: {}", 
                     subscription.getOwnerSubscriptionId());

            return ResponseEntity.status(HttpStatus.CREATED).body(response);

        } catch (Exception e) {
            log.error("Error processing subscription payment success - ownerId: {}, versionId: {}, error: {}",
                     ownerId, versionId, e.getMessage(), e);

            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("error", e.getClass().getSimpleName());
            errorResponse.put("message", e.getMessage());

            if (e.getMessage().contains("duplicate") || e.getMessage().contains("Duplicate")) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(errorResponse);
            }
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorResponse);
        }
    }

    /**
     * Handle failed subscription payment
     * Called by payment gateway webhook on failed transaction
     * 
     * @param ownerId - Owner UUID
     * @param versionId - Subscription version UUID
     * @param reason - Failure reason
     */
    @PostMapping("/failure")
    public ResponseEntity<Map<String, Object>> handlePaymentFailure(
            @RequestParam UUID ownerId,
            @RequestParam UUID versionId,
            @RequestParam(required = false) String reason
    ) {
        log.warn("Received subscription payment failure callback - ownerId: {}, versionId: {}, reason: {}",
                 ownerId, versionId, reason);

        try {
            paymentService.handleSubscriptionPaymentFailure(ownerId, versionId, reason);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Payment failure recorded");
            response.put("reason", reason);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error processing subscription payment failure - ownerId: {}, error: {}",
                     ownerId, e.getMessage(), e);

            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("error", e.getClass().getSimpleName());
            errorResponse.put("message", e.getMessage());

            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }

    /**
     * Validate subscription payment request before processing
     * Pre-validation check to prevent invalid payments from being processed
     * 
     * Returns 200 OK if valid, 400 if invalid
     */
    @GetMapping("/validate")
    public ResponseEntity<Map<String, Object>> validatePaymentRequest(
            @RequestParam UUID ownerId,
            @RequestParam UUID versionId,
            @RequestParam(required = false) BigDecimal pricePaid
    ) {
        log.debug("Validating subscription payment request - ownerId: {}, versionId: {}",
                 ownerId, versionId);

        try {
            if (pricePaid == null) {
                pricePaid = BigDecimal.ZERO;
            }

            paymentService.validateSubscriptionPaymentRequest(ownerId, versionId, pricePaid);

            Map<String, Object> response = new HashMap<>();
            response.put("valid", true);
            response.put("message", "Payment request is valid");

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.warn("Subscription payment validation failed - ownerId: {}, versionId: {}, error: {}",
                     ownerId, versionId, e.getMessage());

            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("valid", false);
            errorResponse.put("error", e.getClass().getSimpleName());
            errorResponse.put("message", e.getMessage());

            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorResponse);
        }
    }

    /**
     * Check if owner has active subscription
     * Used for pre-purchase checks on frontend
     */
    @GetMapping("/has-active")
    public ResponseEntity<Map<String, Object>> checkActiveSubscription(
            @RequestParam UUID ownerId
    ) {
        try {
            boolean hasActive = paymentService.hasActiveSubscription(ownerId);

            Map<String, Object> response = new HashMap<>();
            response.put("hasActive", hasActive);
            response.put("ownerId", ownerId);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error checking active subscription - ownerId: {}, error: {}",
                     ownerId, e.getMessage(), e);

            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("error", e.getMessage());

            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }

    /**
     * Get current subscription for owner
     * Returns active subscription if exists
     */
    @GetMapping("/current")
    public ResponseEntity<Map<String, Object>> getCurrentSubscription(
            @RequestParam UUID ownerId
    ) {
        try {
            OwnerSubscription subscription = paymentService.getSubscriptionByOwner(ownerId);

            if (subscription == null) {
                Map<String, Object> emptyResponse = new HashMap<>();
                emptyResponse.put("hasSubscription", false);
                return ResponseEntity.ok(emptyResponse);
            }

            Map<String, Object> response = new HashMap<>();
            response.put("hasSubscription", true);
            response.put("subscriptionId", subscription.getOwnerSubscriptionId());
            response.put("status", subscription.getStatus());
            response.put("nextRenewalDate", subscription.getNextRenewalDate());
            response.put("billingCycle", subscription.getBillingCycle());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error getting current subscription - ownerId: {}, error: {}",
                     ownerId, e.getMessage(), e);

            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("error", e.getMessage());

            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }
}
