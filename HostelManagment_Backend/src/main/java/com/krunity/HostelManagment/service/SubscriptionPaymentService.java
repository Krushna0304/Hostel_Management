package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.exception.DuplicateSubscriptionException;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.*;
import com.krunity.HostelManagment.enums.SubscriptionStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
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
    private SubscriptionPlanVersionRepository subscriptionPlanVersionRepository;

    public SubscriptionPaymentService(
            OwnerSubscriptionRepository subscriptionRepository,
            SubscriptionPlanVersionRepository versionRepository,
            OwnerSubscriptionFeatureRepository ownerFeatureRepository,
            OwnerFeatureUsageRepository featureUsageRepository,
            SubscriptionAuditTrailRepository auditTrailRepository,
            SubscriptionTransitionService transitionService,
            SubscriptionAuditTrailService auditService,
            UserRepository userRepository
    ) {
        this.subscriptionRepository = subscriptionRepository;
        this.versionRepository = versionRepository;
        this.ownerFeatureRepository = ownerFeatureRepository;
        this.featureUsageRepository = featureUsageRepository;
        this.auditTrailRepository = auditTrailRepository;
        this.transitionService = transitionService;
        this.auditService = auditService;
        this.userRepository = userRepository;
        this.subscriptionPlanVersionRepository = versionRepository;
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

        // ==================== DUPLICATE PURCHASE PREVENTION ====================
        transitionService.validateDuplicatePurchase(ownerId, versionId);
        // If validateDuplicatePurchase doesn't throw, we're safe to proceed

        // ==================== CHECK FOR PENDING_PAYMENT SUBSCRIPTION ====================
        // If owner has a pending payment subscription, transition it to ACTIVE
        OwnerSubscription pendingSubscription = subscriptionRepository.findByOwnerAndStatus(ownerId, SubscriptionStatus.PENDING_PAYMENT)
                .orElse(null);
        
        if (pendingSubscription != null) {
            log.info("Pending payment subscription found - transitioning to ACTIVE - subscriptionId: {}, ownerId: {}",
                     pendingSubscription.getOwnerSubscriptionId(), ownerId);
            
            // Transition from PENDING_PAYMENT to ACTIVE
            LocalDateTime now = LocalDateTime.now();
            LocalDate today = now.toLocalDate();
            LocalDate nextRenewal = calculateNextRenewalDate(today, billingCycle);

            pendingSubscription.setStatus(SubscriptionStatus.ACTIVE);
            pendingSubscription.setPricePaid(pricePaid);
            pendingSubscription.setStartDate(now);
            pendingSubscription.setEndDate(calculateEndDate(now, billingCycle));
            pendingSubscription.setCurrentBillingPeriodStart(today);
            pendingSubscription.setCurrentBillingPeriodEnd(nextRenewal.minusDays(1));
            pendingSubscription.setNextRenewalDate(nextRenewal);
            pendingSubscription.setAutoRenew(true);

            pendingSubscription = subscriptionRepository.save(pendingSubscription);
            log.info("Pending subscription activated after payment - subscriptionId: {}, ownerId: {}",
                     pendingSubscription.getOwnerSubscriptionId(), ownerId);

            // ==================== COPY FEATURES TO OWNER ====================
            initializeOwnerFeatures(pendingSubscription, version);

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

        // ==================== CHECK FOR ACTIVE SUBSCRIPTION ====================
        // If owner already has an active subscription, this is a renewal (not a new purchase)
        OwnerSubscription existingSubscription = subscriptionRepository.findActiveByOwnerId(ownerId);
        
        if (existingSubscription != null) {
            // This is a renewal - the subscription will auto-renew at cycle boundary via scheduled job
            // For now, just log it
            log.info("Renewal payment received for existing subscription - subscriptionId: {}, ownerId: {}",
                     existingSubscription.getOwnerSubscriptionId(), ownerId);
            return existingSubscription;
        }

        // ==================== CREATE NEW SUBSCRIPTION ====================
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        LocalDate nextRenewal = calculateNextRenewalDate(today, billingCycle);

        OwnerSubscription subscription = OwnerSubscription.builder()
                .owner(owner)
                .version(version)
                .status(SubscriptionStatus.ACTIVE)
                .pricePaid(pricePaid)
                .billingCycle(billingCycle)
                .startDate(now)
                .endDate(calculateEndDate(now, billingCycle))
                .currentBillingPeriodStart(today)
                .currentBillingPeriodEnd(nextRenewal.minusDays(1))
                .nextRenewalDate(nextRenewal)
                .autoRenew(true)
                .isActive(true)
                .build();

        subscription = subscriptionRepository.save(subscription);
        log.info("New subscription created via payment - subscriptionId: {}, ownerId: {}, versionId: {}",
                 subscription.getOwnerSubscriptionId(), ownerId, versionId);

        // ==================== COPY FEATURES TO OWNER ====================
        initializeOwnerFeatures(subscription, version);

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

    /**
     * Initialize owner subscription features from version
     * Copies all features from the version into the owner subscription
     * 
     * This is currently a stub pending feature model finalization.
     * When implemented, this will:
     * 1. Fetch all SubscriptionVersionFeature records for the version
     * 2. Create corresponding OwnerSubscriptionFeature entities
     * 3. Link them to the owner's subscription
     */
    private void initializeOwnerFeatures(OwnerSubscription subscription, SubscriptionPlanVersion version) {
        log.info("Initializing owner subscription features - subscriptionId: {}, versionId: {}, planName: {}",
                 subscription.getOwnerSubscriptionId(), version.getVersionId(), version.getPlan().getPlanName());
        
        // TODO: Implement feature copying when feature model is finalized
        // Step 1: List<SubscriptionVersionFeature> versionFeatures = versionFeatureRepository.findByVersion(version);
        // Step 2: For each feature, create OwnerSubscriptionFeature and persist
        log.debug("Feature initialization pending - no features copied at this time");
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
    private LocalDateTime calculateEndDate(LocalDateTime startDate, String billingCycle) {
        if ("ANNUAL".equalsIgnoreCase(billingCycle)) {
            return startDate.plusYears(1);
        } else {
            return startDate.plusMonths(1);
        }
    }

    /**
     * Calculate next renewal date
     */
    private LocalDate calculateNextRenewalDate(LocalDate currentDate, String billingCycle) {
        if ("ANNUAL".equalsIgnoreCase(billingCycle)) {
            return currentDate.plusYears(1);
        } else {
            return currentDate.plusMonths(1);
        }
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
        if ("ANNUAL".equalsIgnoreCase(billingCycle) && version.getPriceAnnually() != null) {
            amountInRupees = version.getPriceAnnually().longValue();
        } else {
            amountInRupees = version.getPriceMonthly().longValue();
        }

        log.debug("Calculated amount for subscription - amountInRupees: {}, billingCycle: {}", 
                  amountInRupees, billingCycle);

        // This method will be called by the controller/service layer which has access to PaymentService
        // The actual order creation is delegated to PaymentService.createSubscriptionPaymentOrder()
        // This is just a validation layer - the real implementation is in PaymentService
        return null;  // Will be implemented via PaymentService injection in controller
    }
}
