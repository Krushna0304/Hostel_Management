package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.OwnerSubscriptionDto;
import com.krunity.HostelManagment.enums.SubscriptionStatus;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Owner Subscription Service
 * Core service for subscription retrieval, status management, feature access, and validation
 * Provides read/write operations for subscription lifecycle
 */
@Service
@Slf4j
@Transactional
public class OwnerSubscriptionService {

    private final OwnerSubscriptionRepository subscriptionRepository;
    private final SubscriptionVersionFeatureRepository versionFeatureRepository;
    private final OwnerSubscriptionFeatureRepository ownerSubscriptionFeatureRepository;
    private final OwnerFeatureUsageRepository featureUsageRepository;
    private final SubscriptionPendingTransitionRepository pendingTransitionRepository;

    public OwnerSubscriptionService(
            OwnerSubscriptionRepository subscriptionRepository,
            SubscriptionVersionFeatureRepository versionFeatureRepository,
            OwnerSubscriptionFeatureRepository ownerSubscriptionFeatureRepository,
            OwnerFeatureUsageRepository featureUsageRepository,
            SubscriptionPendingTransitionRepository pendingTransitionRepository
    ) {
        this.subscriptionRepository = subscriptionRepository;
        this.versionFeatureRepository = versionFeatureRepository;
        this.ownerSubscriptionFeatureRepository = ownerSubscriptionFeatureRepository;
        this.featureUsageRepository = featureUsageRepository;
        this.pendingTransitionRepository = pendingTransitionRepository;
    }

    // ==================== CORE SUBSCRIPTION METHODS ====================

    /**
     * Get active subscription for owner
     * @throws NotFoundException if owner has no active subscription
     */
    public OwnerSubscription getActiveSubscription(UUID ownerId) {
        log.info("Fetching active subscription for owner - ownerId: {}", ownerId);
        
        OwnerSubscription subscription = subscriptionRepository.findByOwner_UserIdAndIsActiveTrue(ownerId)
                .orElseThrow(() -> {
                    log.warn("No active subscription found for owner - ownerId: {}", ownerId);
                    return new NotFoundException("Active subscription not found for this owner");
                });
        
        log.debug("Found active subscription - subscriptionId: {}, status: {}", 
                 subscription.getOwnerSubscriptionId(), subscription.getStatus());
        
        return subscription;
    }

    /**
     * Check if owner has an active subscription
     */
    @Transactional(readOnly = true)
    public boolean hasActiveSubscription(UUID ownerId) {
        return subscriptionRepository.hasActiveSubscription(ownerId);
    }

    /**
     * Get subscription by ID (ownership check should be done by caller)
     */
    @Transactional(readOnly = true)
    public OwnerSubscription getSubscriptionById(UUID subscriptionId) {
        return subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new NotFoundException("Subscription not found"));
    }

    /**
     * Get current subscription for owner as DTO
     */
    @Transactional(readOnly = true)
    public OwnerSubscriptionDto.CurrentSubscription getCurrentSubscription(UUID ownerId) {
        log.info("Fetching current subscription for owner - ownerId: {}", ownerId);

        OwnerSubscription subscription = getActiveSubscription(ownerId);
        return convertToCurrentSubscription(subscription, ownerId);
    }

    /**
     * Get subscription summary for owner
     */
    @Transactional(readOnly = true)
    public OwnerSubscriptionDto.SubscriptionSummary getSubscriptionSummary(UUID ownerId) {
        log.info("Fetching subscription summary for owner - ownerId: {}", ownerId);

        OwnerSubscription subscription = getActiveSubscription(ownerId);

        String statusMessage = getStatusMessage(subscription);
        boolean canUpgrade = canUpgrade(subscription);
        boolean canDowngrade = canDowngrade(subscription);

        return OwnerSubscriptionDto.SubscriptionSummary.builder()
                .subscriptionId(subscription.getOwnerSubscriptionId())
                .status(subscription.getStatus() != null ? subscription.getStatus().toString() : null)
                .planName(subscription.getVersion() != null ? subscription.getVersion().getPlan().getPlanName() : "Free Plan")
                .nextRenewalDate(subscription.getNextRenewalDate())
                .autoRenew(subscription.getAutoRenew())
                .monthlyPrice(subscription.getVersion() != null ? subscription.getVersion().getPriceMonthly() : null)
                .billingCycle(subscription.getBillingCycle())
                .canUpgrade(canUpgrade)
                .canDowngrade(canDowngrade)
                .message(statusMessage)
                .build();
    }

    /**
     * Get subscription features
     */
    @Transactional(readOnly = true)
    public List<OwnerSubscriptionFeature> getSubscriptionFeatures(UUID ownerSubscriptionId) {
        log.info("Fetching features for subscription - subscriptionId: {}", ownerSubscriptionId);
        
        return ownerSubscriptionFeatureRepository.findByOwnerSubscriptionId(ownerSubscriptionId);
    }

    /**
     * Get feature limit for owner's subscription
     * Handles customized limits
     */
    @Transactional(readOnly = true)
    public Long getFeatureLimit(UUID ownerId, String featureCode) {
        log.debug("Fetching feature limit - ownerId: {}, featureCode: {}", ownerId, featureCode);
        
        OwnerSubscription subscription = getActiveSubscription(ownerId);
        
        Optional<OwnerSubscriptionFeature> feature = ownerSubscriptionFeatureRepository
                .findByOwnerSubscriptionIdAndFeatureCode(subscription.getOwnerSubscriptionId(), featureCode);
        
        if (feature.isPresent()) {
            return feature.get().getLimitValue();
        }
        
        log.warn("Feature not found for owner - featureCode: {}", featureCode);
        return null;
    }

    /**
     * Check if feature is enabled for owner's subscription
     */
    @Transactional(readOnly = true)
    public boolean isFeatureEnabled(UUID ownerId, String featureCode) {
        log.debug("Checking feature enabled - ownerId: {}, featureCode: {}", ownerId, featureCode);
        
        OwnerSubscription subscription = getActiveSubscription(ownerId);
        
        Optional<OwnerSubscriptionFeature> feature = ownerSubscriptionFeatureRepository
                .findByOwnerSubscriptionIdAndFeatureCode(subscription.getOwnerSubscriptionId(), featureCode);
        
        return feature.map(OwnerSubscriptionFeature::getIsIncluded).orElse(false);
    }

    /**
     * Get next renewal date for owner's subscription
     */
    @Transactional(readOnly = true)
    public LocalDate getNextRenewalDate(UUID ownerId) {
        log.debug("Fetching next renewal date - ownerId: {}", ownerId);
        
        OwnerSubscription subscription = getActiveSubscription(ownerId);
        return subscription.getNextRenewalDate();
    }

    /**
     * Get pending transitions for owner
     */
    @Transactional(readOnly = true)
    public List<SubscriptionPendingTransition> getPendingTransitions(UUID ownerId) {
        log.info("Fetching pending transitions for owner - ownerId: {}", ownerId);
        
        return pendingTransitionRepository.findByOwnerIdAndStatus(ownerId);
    }

    /**
     * Get feature usage for owner
     * Returns current usage vs limit for each feature
     */
    @Transactional(readOnly = true)
    public OwnerSubscriptionDto.FeatureUsageResponse getFeatureUsage(UUID ownerId) {
        log.info("Fetching feature usage for owner - ownerId: {}", ownerId);

        // Get active subscription
        OwnerSubscription subscription = getActiveSubscription(ownerId);
        SubscriptionPlanVersion version = subscription.getVersion();

        if (version == null) {
            log.warn("No version found for subscription - subscriptionId: {}", subscription.getOwnerSubscriptionId());
            return OwnerSubscriptionDto.FeatureUsageResponse.builder()
                    .subscriptionId(subscription.getOwnerSubscriptionId())
                    .planName("Unknown Plan")
                    .status(subscription.getStatus() != null ? subscription.getStatus().toString() : "UNKNOWN")
                    .features(new ArrayList<>())
                    .lastUpdated(LocalDateTime.now())
                    .build();
        }

        // Get all subscription features (with limits)
        List<OwnerSubscriptionFeature> subscriptionFeatures = ownerSubscriptionFeatureRepository
                .findByOwnerSubscriptionId(subscription.getOwnerSubscriptionId());

        log.debug("Found {} subscription features for owner", subscriptionFeatures.size());

        // Get usage data for all features
        List<OwnerFeatureUsage> usageData = featureUsageRepository.findByOwnerId(ownerId);
        Map<String, OwnerFeatureUsage> usageMap = usageData.stream()
                .collect(Collectors.toMap(OwnerFeatureUsage::getFeatureCode, u -> u));

        log.debug("Found {} usage records for owner", usageData.size());

        // Build feature usage details
        List<OwnerSubscriptionDto.FeatureUsageDetail> featureUsageDetails = subscriptionFeatures.stream()
                .map(feature -> {
                    OwnerFeatureUsage usage = usageMap.get(feature.getFeatureCode());
                    long currentUsage = usage != null ? usage.getUsedValue() : 0L;
                    long limitValue = feature.getLimitValue() != null ? feature.getLimitValue() : 0L;

                    // Calculate percentage used
                    double percentageUsed = 0.0;
                    if (limitValue > 0) {
                        percentageUsed = (double) currentUsage / limitValue * 100;
                    }

                    // Determine usage status
                    String usageStatus = determineUsageStatus(currentUsage, limitValue, percentageUsed);

                    return OwnerSubscriptionDto.FeatureUsageDetail.builder()
                            .featureCode(feature.getFeatureCode())
                            .featureName(feature.getFeatureName())
                            .currentUsage(currentUsage)
                            .limitValue(limitValue)
                            .percentageUsed(percentageUsed)
                            .usageStatus(usageStatus)
                            .isIncluded(feature.getIsIncluded())
                            .lastUpdated(usage != null ? usage.getUpdatedAt() : LocalDateTime.now())
                            .build();
                })
                .collect(Collectors.toList());

        log.debug("Built {} feature usage details", featureUsageDetails.size());

        return OwnerSubscriptionDto.FeatureUsageResponse.builder()
                .subscriptionId(subscription.getOwnerSubscriptionId())
                .planName(version.getPlan().getPlanName())
                .status(subscription.getStatus() != null ? subscription.getStatus().toString() : "UNKNOWN")
                .features(featureUsageDetails)
                .lastUpdated(LocalDateTime.now())
                .build();
    }

    // ==================== HELPER METHODS ====================

    /**
     * Determine usage status based on percentage used
     * Thresholds: 0-75% = AVAILABLE, 75-99% = APPROACHING_LIMIT, 100%+ = LIMIT_EXCEEDED
     */
    private String determineUsageStatus(long currentUsage, long limitValue, double percentageUsed) {
        if (limitValue <= 0) {
            return "AVAILABLE"; // No limit set
        }

        if (percentageUsed >= 100) {
            return "LIMIT_EXCEEDED";
        } else if (percentageUsed >= 75) {
            return "APPROACHING_LIMIT";
        } else {
            return "AVAILABLE";
        }
    }

    /**
     * Convert subscription model to DTO
     */
    @Transactional(readOnly = true)
    private OwnerSubscriptionDto.CurrentSubscription convertToCurrentSubscription(
            OwnerSubscription subscription, UUID ownerId
    ) {
        OwnerSubscriptionDto.PlanInfo planInfo = null;
        
        if (subscription.getVersion() != null) {
            List<OwnerSubscriptionFeature> features = ownerSubscriptionFeatureRepository
                    .findByOwnerSubscriptionId(subscription.getOwnerSubscriptionId());
            
            List<OwnerSubscriptionDto.FeatureInfo> featureInfos = features.stream()
                    .map(f -> OwnerSubscriptionDto.FeatureInfo.builder()
                            .featureId(f.getOwnerSubscriptionFeatureId())
                            .featureCode(f.getFeatureCode())
                            .featureName(f.getFeatureName())
                            .featureDescription(f.getFeatureName())
                            .isIncluded(f.getIsIncluded())
                            .limitValue(f.getLimitValue())
                            .build())
                    .collect(Collectors.toList());

            SubscriptionPlanVersion version = subscription.getVersion();
            SubscriptionPlan plan = version.getPlan();
            
            planInfo = OwnerSubscriptionDto.PlanInfo.builder()
                    .planId(plan.getPlanId())
                    .versionId(version.getVersionId())
                    .planName(plan.getPlanName())
                    .planSlug(plan.getPlanSlug())
                    .description(plan.getDescription())
                    .priceMonthly(version.getPriceMonthly())
                    .priceQuarterly(version.getPriceQuarterly())
                    .priceAnnually(version.getPriceAnnually())
                    .trialDays(version.getTrialDays())
                    .gracePeriodDays(version.getGracePeriodDays())
                    .features(featureInfos)
                    .build();
        }

        return OwnerSubscriptionDto.CurrentSubscription.builder()
                .subscriptionId(subscription.getOwnerSubscriptionId())
                .ownerId(ownerId)
                .plan(planInfo)
                .status(subscription.getStatus() != null ? subscription.getStatus().toString() : null)
                .billingCycle(subscription.getBillingCycle())
                .autoRenew(subscription.getAutoRenew())
                .currentBillingPeriodStart(subscription.getCurrentBillingPeriodStart())
                .currentBillingPeriodEnd(subscription.getCurrentBillingPeriodEnd())
                .nextRenewalDate(subscription.getNextRenewalDate())
                .endDate(subscription.getEndDate())
                .trialStartedAt(subscription.getTrialStartedAt())
                .trialEndsAt(subscription.getTrialEndsAt())
                .gracePeriodEndsAt(subscription.getGracePeriodEndsAt())
                .suspendedAt(subscription.getSuspendedAt())
                .monthlyPrice(subscription.getVersion() != null ? subscription.getVersion().getPriceMonthly() : null)
                .quarterlyPrice(subscription.getVersion() != null ? subscription.getVersion().getPriceQuarterly() : null)
                .annualPrice(subscription.getVersion() != null ? subscription.getVersion().getPriceAnnually() : null)
                .createdAt(subscription.getCreatedAt())
                .updatedAt(subscription.getUpdatedAt())
                .build();
    }

    /**
     * Get status message for UI display
     */
    private String getStatusMessage(OwnerSubscription subscription) {
        if (subscription.getStatus() == null) {
            return "Subscription status unknown.";
        }
        switch (subscription.getStatus()) {
            case TRIAL:
                return "Your trial period is active. Subscribe to continue using the platform after trial ends.";
            case GRACE_PERIOD:
                return "Your subscription has expired. Please renew to avoid service interruption.";
            case SUSPENDED:
                return "Your subscription is suspended. Contact support for assistance.";
            case CANCELLED:
                return "Your subscription has been canceled. You can reactivate it anytime.";
            case EXPIRED:
                return "Your subscription has expired. Please renew to continue using the platform.";
            case ACTIVE:
                return "Your subscription is active and in good standing.";
            case EXPIRING:
                return "Your subscription will expire soon. Please renew to continue service.";
            default:
                return "Subscription status: " + subscription.getStatus();
        }
    }

    /**
     * Check if owner can upgrade to higher tier
     */
    private boolean canUpgrade(OwnerSubscription subscription) {
        // Owner can upgrade if subscription is active or in grace period
        return subscription.getStatus() == SubscriptionStatus.ACTIVE || 
               subscription.getStatus() == SubscriptionStatus.GRACE_PERIOD;
    }

    /**
     * Check if owner can downgrade to lower tier
     */
    private boolean canDowngrade(OwnerSubscription subscription) {
        // Owner can downgrade if subscription is active
        return subscription.getStatus() == SubscriptionStatus.ACTIVE;
    }
}
