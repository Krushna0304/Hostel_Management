package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.exception.DuplicateSubscriptionException;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.exception.ValidationException;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.krunity.HostelManagment.enums.SubscriptionStatus;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Subscription Transition Service
 * Handles complex subscription lifecycle transitions:
 * - Upgrades: Immediate with pro-ration calculation
 * - Downgrades: Scheduled for next billing cycle
 * - Duplicate purchase validation
 */
@Service
@Slf4j
@Transactional
public class SubscriptionTransitionService {

    private final OwnerSubscriptionRepository subscriptionRepository;
    private final SubscriptionPendingTransitionRepository pendingTransitionRepository;
    private final SubscriptionVersionFeatureRepository versionFeatureRepository;
    private final OwnerSubscriptionFeatureRepository ownerSubscriptionFeatureRepository;
    private final OwnerFeatureUsageRepository featureUsageRepository;
    private final SubscriptionAuditTrailService auditService;
    private final UserRepository userRepository;

    public SubscriptionTransitionService(
            OwnerSubscriptionRepository subscriptionRepository,
            SubscriptionPendingTransitionRepository pendingTransitionRepository,
            SubscriptionVersionFeatureRepository versionFeatureRepository,
            OwnerSubscriptionFeatureRepository ownerSubscriptionFeatureRepository,
            OwnerFeatureUsageRepository featureUsageRepository,
            SubscriptionAuditTrailService auditService,
            UserRepository userRepository
    ) {
        this.subscriptionRepository = subscriptionRepository;
        this.pendingTransitionRepository = pendingTransitionRepository;
        this.versionFeatureRepository = versionFeatureRepository;
        this.ownerSubscriptionFeatureRepository = ownerSubscriptionFeatureRepository;
        this.featureUsageRepository = featureUsageRepository;
        this.auditService = auditService;
        this.userRepository = userRepository;
    }

    // ==================== DUPLICATE PURCHASE VALIDATION ====================

    /**
     * Validate duplicate purchase attempt
     * Throws exception if owner already has active subscription to same/equivalent plan
     */
    public void validateDuplicatePurchase(UUID ownerId, UUID targetVersionId) {
        log.info("Validating duplicate purchase - ownerId: {}, targetVersionId: {}", ownerId, targetVersionId);

        Optional<OwnerSubscription> activeSubscription = subscriptionRepository
                .findByOwner_UserIdAndIsActiveTrue(ownerId);

        if (activeSubscription.isEmpty()) {
            log.debug("No active subscription found - purchase allowed");
            return; // No active subscription, not a duplicate
        }

        OwnerSubscription current = activeSubscription.get();
        SubscriptionPlanVersion currentVersion = current.getVersion();
        SubscriptionPlanVersion targetVersion = getVersionOrThrow(targetVersionId);

        // Check if same plan
        if (currentVersion.getPlan().getPlanId().equals(targetVersion.getPlan().getPlanId())) {
            log.warn("Duplicate plan purchase attempt - ownerId: {}, planId: {}", 
                     ownerId, currentVersion.getPlan().getPlanId());
            throw new DuplicateSubscriptionException(
                "You already have an active subscription to this plan. Use upgrade/downgrade instead."
            );
        }

        // Check if same tier (equivalent price)
        if (isSameTier(currentVersion, targetVersion)) {
            log.warn("Duplicate tier purchase attempt - ownerId: {}, currentPrice: {}, targetPrice: {}", 
                     ownerId, currentVersion.getPriceMonthly(), targetVersion.getPriceMonthly());
            throw new DuplicateSubscriptionException(
                "You already have an active subscription at this plan tier. Choose a different tier to upgrade or downgrade."
            );
        }

        log.debug("Duplicate purchase validation passed - different plans and tiers");
    }

    /**
     * Check if two versions represent the same tier (same price)
     */
    private boolean isSameTier(SubscriptionPlanVersion v1, SubscriptionPlanVersion v2) {
        // Compare monthly prices (allowing for small floating point differences)
        BigDecimal diff = v1.getPriceMonthly().subtract(v2.getPriceMonthly()).abs();
        BigDecimal tolerance = new BigDecimal("0.01");
        return diff.compareTo(tolerance) <= 0;
    }

    // ==================== UPGRADE LOGIC ====================

    /**
     * Process immediate upgrade with pro-ration
     * Deactivates old subscription, creates new one, charges difference
     */
    public UpgradeResult processUpgrade(UUID ownerId, UUID targetVersionId, String reason) {
        log.info("Processing upgrade - ownerId: {}, targetVersionId: {}, reason: {}", 
                 ownerId, targetVersionId, reason);

        // Validate duplicate
        validateDuplicatePurchase(ownerId, targetVersionId);

        // Get current subscription
        OwnerSubscription currentSubscription = subscriptionRepository
                .findByOwner_UserIdAndIsActiveTrue(ownerId)
                .orElseThrow(() -> new NotFoundException("Current subscription not found"));

        SubscriptionPlanVersion currentVersion = currentSubscription.getVersion();
        SubscriptionPlanVersion targetVersion = getVersionOrThrow(targetVersionId);

        // Validate upgrade (not downgrade)
        if (targetVersion.getPriceMonthly().compareTo(currentVersion.getPriceMonthly()) <= 0) {
            log.warn("Invalid upgrade attempt (not higher tier) - ownerId: {}, current: {}, target: {}", 
                     ownerId, currentVersion.getPriceMonthly(), targetVersion.getPriceMonthly());
            throw new ValidationException("Target plan must be higher tier than current plan for upgrade");
        }

        // Calculate pro-ration
        ProrationDetails proration = calculateProration(
                currentVersion.getPriceMonthly(),
                targetVersion.getPriceMonthly(),
                currentSubscription.getNextRenewalDate()
        );

        log.debug("Pro-ration calculated - chargeAmount: {}", proration.getChargeAmount());

        // Deactivate current subscription
        currentSubscription.setStatus(SubscriptionStatus.UPGRADED);
        currentSubscription.setIsActive(false);
        currentSubscription.setEndDate(LocalDateTime.now());
        subscriptionRepository.save(currentSubscription);

        // Create new subscription with old renewal date preserved
        User owner = currentSubscription.getOwner();
        LocalDateTime now = LocalDateTime.now();
        
        OwnerSubscription newSubscription = OwnerSubscription.builder()
                .owner(owner)
                .version(targetVersion)
                .status(SubscriptionStatus.ACTIVE)
                .pricePaid(targetVersion.getPriceMonthly())
                .billingCycle(currentSubscription.getBillingCycle())
                .startDate(now)
                .endDate(calculateEndDate(currentSubscription.getNextRenewalDate(), 
                                         currentSubscription.getBillingCycle()))
                .currentBillingPeriodStart(LocalDate.now())
                .currentBillingPeriodEnd(currentSubscription.getNextRenewalDate().minusDays(1))
                .nextRenewalDate(currentSubscription.getNextRenewalDate()) // Preserve
                .autoRenew(currentSubscription.getAutoRenew())
                .isActive(true)
                .build();

        newSubscription = subscriptionRepository.save(newSubscription);
        log.info("New subscription created for upgrade - subscriptionId: {}", 
                 newSubscription.getOwnerSubscriptionId());

        // Copy features from new version
        copyFeaturesFromVersion(newSubscription, targetVersion);

        // Reset usage counters
        resetUsageCounters(owner);

        // Lock new version
        targetVersion.setIsLocked(true);
        // TODO: Save version using proper repository

        // Log audit trail
        auditService.logTransition(
                newSubscription.getOwnerSubscriptionId(),
                ownerId,
                "UPGRADED",
                currentVersion.getVersionId(),
                targetVersion.getVersionId(),
                currentVersion.getPriceMonthly(),
                targetVersion.getPriceMonthly(),
                proration.getChargeAmount(),
                reason,
                "OWNER"
        );

        log.info("Upgrade processed - subscriptionId: {}, chargeAmount: {}", 
                 newSubscription.getOwnerSubscriptionId(), proration.getChargeAmount());

        return UpgradeResult.builder()
                .subscriptionId(newSubscription.getOwnerSubscriptionId())
                .fromVersionId(currentVersion.getVersionId())
                .toVersionId(targetVersion.getVersionId())
                .chargeAmount(proration.getChargeAmount())
                .appliedAt(now)
                .build();
    }

    // ==================== DOWNGRADE LOGIC ====================

    /**
     * Pend downgrade for next billing cycle
     * Creates SubscriptionPendingTransition to be processed at renewal date
     */
    public PendDowngradeResult pendDowngrade(UUID ownerId, UUID targetVersionId, String reason) {
        log.info("Pending downgrade - ownerId: {}, targetVersionId: {}, reason: {}", 
                 ownerId, targetVersionId, reason);

        // Validate duplicate
        validateDuplicatePurchase(ownerId, targetVersionId);

        // Get current subscription
        OwnerSubscription currentSubscription = subscriptionRepository
                .findByOwner_UserIdAndIsActiveTrue(ownerId)
                .orElseThrow(() -> new NotFoundException("Current subscription not found"));

        SubscriptionPlanVersion currentVersion = currentSubscription.getVersion();
        SubscriptionPlanVersion targetVersion = getVersionOrThrow(targetVersionId);

        // Validate downgrade (not upgrade)
        if (targetVersion.getPriceMonthly().compareTo(currentVersion.getPriceMonthly()) >= 0) {
            log.warn("Invalid downgrade attempt (not lower tier) - ownerId: {}, current: {}, target: {}", 
                     ownerId, currentVersion.getPriceMonthly(), targetVersion.getPriceMonthly());
            throw new ValidationException("Target plan must be lower tier than current plan for downgrade");
        }

        // Check for existing pending downgrade
        Optional<SubscriptionPendingTransition> existingPending = pendingTransitionRepository
                .findPendingByOwnerSubscriptionId(currentSubscription.getOwnerSubscriptionId());

        if (existingPending.isPresent()) {
            log.warn("Already have pending downgrade - subscriptionId: {}", 
                     currentSubscription.getOwnerSubscriptionId());
            throw new ValidationException(
                "You already have a pending downgrade. Cancel it first before requesting another."
            );
        }

        // Create pending transition for next renewal date
        SubscriptionPendingTransition pendingTransition = SubscriptionPendingTransition.builder()
                .ownerSubscription(currentSubscription)
                .owner(currentSubscription.getOwner())
                .transitionType("DOWNGRADE")
                .fromVersion(currentVersion)
                .toVersion(targetVersion)
                .scheduledDate(currentSubscription.getNextRenewalDate())
                .status("PENDING")
                .reason(reason)
                .build();

        pendingTransition = pendingTransitionRepository.save(pendingTransition);
        log.info("Pending downgrade created - transitionId: {}, scheduledDate: {}", 
                 pendingTransition.getTransitionId(), pendingTransition.getScheduledDate());

        // Log audit trail
        auditService.logTransition(
                currentSubscription.getOwnerSubscriptionId(),
                ownerId,
                "DOWNGRADE_SCHEDULED",
                currentVersion.getVersionId(),
                targetVersion.getVersionId(),
                currentVersion.getPriceMonthly(),
                targetVersion.getPriceMonthly(),
                null, // No pro-ration for downgrades
                reason + " (scheduled for " + currentSubscription.getNextRenewalDate() + ")",
                "OWNER"
        );

        log.info("Downgrade pending - effectiveDate: {}", currentSubscription.getNextRenewalDate());

        return PendDowngradeResult.builder()
                .pendingTransitionId(pendingTransition.getTransitionId())
                .fromVersionId(currentVersion.getVersionId())
                .toVersionId(targetVersion.getVersionId())
                .scheduledDate(currentSubscription.getNextRenewalDate())
                .createdAt(LocalDateTime.now())
                .build();
    }

    /**
     * Cancel pending downgrade
     */
    public void cancelPendingDowngrade(UUID transitionId) {
        log.info("Cancelling pending downgrade - transitionId: {}", transitionId);

        SubscriptionPendingTransition transition = pendingTransitionRepository.findById(transitionId)
                .orElseThrow(() -> new NotFoundException("Pending transition not found"));

        if (!"PENDING".equals(transition.getStatus())) {
            log.warn("Cannot cancel non-pending transition - transitionId: {}, status: {}", 
                     transitionId, transition.getStatus());
            throw new ValidationException("Only pending transitions can be cancelled");
        }

        transition.setStatus("CANCELLED");
        pendingTransitionRepository.save(transition);

        log.info("Pending downgrade cancelled - transitionId: {}", transitionId);
    }

    // ==================== PRORATION CALCULATION ====================

    /**
     * Calculate pro-ration amount for upgrade
     * Formula: daysRemaining × (newDailyRate - currentDailyRate)
     */
    private ProrationDetails calculateProration(
            BigDecimal currentPrice,
            BigDecimal newPrice,
            LocalDate renewalDate
    ) {
        log.debug("Calculating pro-ration - currentPrice: {}, newPrice: {}, renewalDate: {}", 
                  currentPrice, newPrice, renewalDate);

        LocalDate today = LocalDate.now();
        long daysRemaining = ChronoUnit.DAYS.between(today, renewalDate);

        if (daysRemaining <= 0) {
            log.warn("No days remaining for pro-ration - daysRemaining: {}", daysRemaining);
            daysRemaining = 1; // At least 1 day
        }

        // Calculate daily rates (assuming 30-day month)
        BigDecimal daysPerMonth = new BigDecimal("30");
        BigDecimal currentDailyRate = currentPrice.divide(daysPerMonth, 2, RoundingMode.HALF_UP);
        BigDecimal newDailyRate = newPrice.divide(daysPerMonth, 2, RoundingMode.HALF_UP);

        // Charge difference for remaining days
        BigDecimal chargeDifference = newDailyRate.subtract(currentDailyRate)
                .multiply(new BigDecimal(daysRemaining))
                .setScale(2, RoundingMode.HALF_UP);

        log.debug("Pro-ration calculated - daysRemaining: {}, dailyDifference: {}, totalCharge: {}", 
                  daysRemaining, newDailyRate.subtract(currentDailyRate), chargeDifference);

        return ProrationDetails.builder()
                .daysRemaining(daysRemaining)
                .currentDailyRate(currentDailyRate)
                .newDailyRate(newDailyRate)
                .chargeAmount(chargeDifference)
                .build();
    }

    // ==================== HELPER METHODS ====================

    /**
     * Get subscription plan version or throw exception
     */
    private SubscriptionPlanVersion getVersionOrThrow(UUID versionId) {
        // TODO: Implement using SubscriptionPlanVersionRepository
        // For now, throw to be implemented
        throw new NotFoundException("Subscription plan version repository not injected");
    }

    /**
     * Copy features from version to owner subscription
     */
    private void copyFeaturesFromVersion(OwnerSubscription subscription, SubscriptionPlanVersion version) {
        log.debug("Copying features for transition - subscriptionId: {}, versionId: {}", 
                  subscription.getOwnerSubscriptionId(), version.getVersionId());

        // Delete old features
        ownerSubscriptionFeatureRepository.deleteByOwnerSubscription_OwnerSubscriptionId(
                subscription.getOwnerSubscriptionId()
        );

        List<SubscriptionVersionFeature> versionFeatures = versionFeatureRepository
                .findByVersionVersionId(version.getVersionId());

        List<OwnerSubscriptionFeature> newFeatures = versionFeatures.stream()
                .map(vf -> OwnerSubscriptionFeature.builder()
                        .ownerSubscription(subscription)
                        .featureCode(vf.getFeatureCode())
                        .featureName(vf.getFeatureName())
                        .valueType(vf.getValueType())
                        .isIncluded(vf.getIsIncluded())
                        .limitValue(vf.getLimitValue())
                        .isCustomized(false)
                        .build())
                .collect(Collectors.toList());

        ownerSubscriptionFeatureRepository.saveAll(newFeatures);
        log.debug("Features copied - count: {}", newFeatures.size());
    }

    /**
     * Reset usage counters for owner
     */
    private void resetUsageCounters(User owner) {
        log.debug("Resetting usage counters for owner - ownerId: {}", owner.getUserId());

        featureUsageRepository.deleteByOwner_UserId(owner.getUserId());
    }

    /**
     * Calculate end date based on billing cycle
     */
    private LocalDateTime calculateEndDate(LocalDate renewalDate, String billingCycle) {
        return renewalDate.atStartOfDay();
    }

    // ==================== RESULT DTOs ====================

    /**
     * Result of upgrade operation
     */
    @lombok.Data
    @lombok.Builder
    public static class UpgradeResult {
        private UUID subscriptionId;
        private UUID fromVersionId;
        private UUID toVersionId;
        private BigDecimal chargeAmount;
        private LocalDateTime appliedAt;
    }

    /**
     * Result of pending downgrade
     */
    @lombok.Data
    @lombok.Builder
    public static class PendDowngradeResult {
        private UUID pendingTransitionId;
        private UUID fromVersionId;
        private UUID toVersionId;
        private LocalDate scheduledDate;
        private LocalDateTime createdAt;
    }

    /**
     * Pro-ration calculation details
     */
    @lombok.Data
    @lombok.Builder
    private static class ProrationDetails {
        private long daysRemaining;
        private BigDecimal currentDailyRate;
        private BigDecimal newDailyRate;
        private BigDecimal chargeAmount;
    }
}
