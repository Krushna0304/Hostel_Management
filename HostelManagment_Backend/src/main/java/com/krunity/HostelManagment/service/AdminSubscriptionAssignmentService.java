package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.exception.ActiveSubscriptionExistsException;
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
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Admin Subscription Assignment Service
 * Handles admin-driven subscription assignment and management
 * Enforces: single active subscription per owner, feature copying, version locking, audit logging
 */
@Service
@Slf4j
@Transactional
public class AdminSubscriptionAssignmentService {

    private final OwnerSubscriptionRepository subscriptionRepository;
    private final SubscriptionVersionFeatureRepository versionFeatureRepository;
    private final OwnerSubscriptionFeatureRepository ownerSubscriptionFeatureRepository;
    private final OwnerFeatureUsageRepository featureUsageRepository;
    private final SubscriptionAuditTrailRepository auditTrailRepository;
    private final UserRepository userRepository;
    private final SubscriptionAuditTrailService auditService;
    private final SubscriptionPlanVersionRepository subscriptionPlanVersionRepository;

    public AdminSubscriptionAssignmentService(
            OwnerSubscriptionRepository subscriptionRepository,
            SubscriptionVersionFeatureRepository versionFeatureRepository,
            OwnerSubscriptionFeatureRepository ownerSubscriptionFeatureRepository,
            OwnerFeatureUsageRepository featureUsageRepository,
            SubscriptionAuditTrailRepository auditTrailRepository,
            UserRepository userRepository,
            SubscriptionAuditTrailService auditService,
            SubscriptionPlanVersionRepository subscriptionPlanVersionRepository
    ) {
        this.subscriptionRepository = subscriptionRepository;
        this.versionFeatureRepository = versionFeatureRepository;
        this.ownerSubscriptionFeatureRepository = ownerSubscriptionFeatureRepository;
        this.featureUsageRepository = featureUsageRepository;
        this.auditTrailRepository = auditTrailRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.subscriptionPlanVersionRepository = subscriptionPlanVersionRepository;
    }

    /**
     * Assign subscription plan version to owner
     * Enforces single active subscription constraint
     * Copies features and initializes usage counters
     * Locks the version
     */
    public OwnerSubscription assignSubscriptionToOwner(
            UUID ownerId, 
            UUID versionId, 
            String reason
    ) {
        log.info("Assigning subscription to owner - ownerId: {}, versionId: {}, reason: {}", 
                 ownerId, versionId, reason);

        // Validate owner exists
        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> {
                    log.warn("Owner not found - ownerId: {}", ownerId);
                    return new NotFoundException("Owner not found");
                });

        // Validate version exists
        SubscriptionPlanVersion version = getAndValidateVersion(versionId);

        // Check for existing active subscription
        Optional<OwnerSubscription> existingActive = subscriptionRepository
                .findByOwner_UserIdAndIsActiveTrue(ownerId);

        if (existingActive.isPresent()) {
            // Only allowed during upgrade scenario, which is handled elsewhere
            // For admin assignment, this is a conflict
            log.warn("Owner already has active subscription - ownerId: {}, subscriptionId: {}", 
                     ownerId, existingActive.get().getOwnerSubscriptionId());
            throw new ActiveSubscriptionExistsException(
                "Owner already has an active subscription. Use subscription transition service for upgrades/downgrades."
            );
        }

        // Create new subscription
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        String billingCycle = BillingCyclePricing.MONTHLY;
        LocalDate nextRenewal = BillingCyclePricing.nextRenewalDate(today, billingCycle);

        OwnerSubscription subscription = OwnerSubscription.builder()
                .owner(owner)
                .version(version)
                .status(SubscriptionStatus.ACTIVE)
                .pricePaid(BillingCyclePricing.priceFor(version, billingCycle))
                .billingCycle(billingCycle)
                .startDate(now)
                .endDate(BillingCyclePricing.endDate(now, billingCycle))
                .currentBillingPeriodStart(today)
                .currentBillingPeriodEnd(nextRenewal.minusDays(1))
                .nextRenewalDate(nextRenewal)
                .autoRenew(false)
                .isActive(true)
                .build();

        subscription = subscriptionRepository.save(subscription);
        log.info("Subscription created - subscriptionId: {}, ownerId: {}", 
                 subscription.getOwnerSubscriptionId(), ownerId);

        // Copy features from version to owner subscription
        copyFeaturesFromVersionToOwner(subscription, version);

        // Initialize usage counters
        initializeUsageCounters(owner, version);

        // Lock the version (immutable after assignment)
        lockVersion(version);

        // Log audit trail
        auditService.logTransition(
                subscription.getOwnerSubscriptionId(),
                ownerId,
                "CREATED",
                null, // no from version
                version.getVersionId(),
                null, // no from price
                version.getPriceMonthly(),
                null, // no pro-ration
                reason,
                "ADMIN"
        );

        log.info("Subscription assignment completed - subscriptionId: {}", 
                 subscription.getOwnerSubscriptionId());

        return subscription;
    }

    /**
     * Customize owner feature limit
     * Mark as customized for audit trail
     */
    public OwnerSubscriptionFeature customizeOwnerFeature(
            UUID ownerSubscriptionId,
            String featureCode,
            Long newLimit
    ) {
        log.info("Customizing feature limit - subscriptionId: {}, featureCode: {}, newLimit: {}", 
                 ownerSubscriptionId, featureCode, newLimit);

        OwnerSubscriptionFeature feature = ownerSubscriptionFeatureRepository
                .findByOwnerSubscriptionIdAndFeatureCode(ownerSubscriptionId, featureCode)
                .orElseThrow(() -> {
                    log.warn("Feature not found - subscriptionId: {}, featureCode: {}", 
                             ownerSubscriptionId, featureCode);
                    return new NotFoundException("Feature not found");
                });

        // Update limit and mark as customized
        feature.setLimitValue(newLimit);
        feature.setIsCustomized(true);
        feature = ownerSubscriptionFeatureRepository.save(feature);

        // Log audit
        OwnerSubscription subscription = feature.getOwnerSubscription();
        auditService.logTransition(
                subscription.getOwnerSubscriptionId(),
                subscription.getOwner().getUserId(),
                "CUSTOMIZED",
                subscription.getVersion().getVersionId(),
                subscription.getVersion().getVersionId(),
                subscription.getVersion().getPriceMonthly(),
                subscription.getVersion().getPriceMonthly(),
                null,
                "Feature customized: " + featureCode + " -> " + newLimit,
                "ADMIN"
        );

        log.info("Feature customization completed - subscriptionId: {}, featureCode: {}", 
                 ownerSubscriptionId, featureCode);

        return feature;
    }

    /**
     * Deactivate/cancel subscription
     */
    public void deactivateSubscription(UUID ownerSubscriptionId, String reason) {
        log.info("Deactivating subscription - subscriptionId: {}, reason: {}", 
                 ownerSubscriptionId, reason);

        OwnerSubscription subscription = subscriptionRepository.findById(ownerSubscriptionId)
                .orElseThrow(() -> {
                    log.warn("Subscription not found - subscriptionId: {}", ownerSubscriptionId);
                    return new NotFoundException("Subscription not found");
                });

        subscription.setStatus(SubscriptionStatus.CANCELLED);
        subscription.setIsActive(false);
        subscription.setCancellationRequestedAt(LocalDateTime.now());
        subscription.setCancellationReason(reason);

        subscriptionRepository.save(subscription);

        // Log audit
        auditService.logTransition(
                subscription.getOwnerSubscriptionId(),
                subscription.getOwner().getUserId(),
                "CANCELLED",
                subscription.getVersion().getVersionId(),
                subscription.getVersion().getVersionId(),
                subscription.getVersion().getPriceMonthly(),
                subscription.getVersion().getPriceMonthly(),
                null,
                reason,
                "ADMIN"
        );

        log.info("Subscription deactivated - subscriptionId: {}", ownerSubscriptionId);
    }

    // ==================== HELPER METHODS ====================

    /**
     * Get and validate subscription plan version
     */
    private SubscriptionPlanVersion getAndValidateVersion(UUID versionId) {
        return subscriptionPlanVersionRepository.findById(versionId)
                .orElse(null); // This is placeholder - would need VersionRepository

        // TODO: Implement proper version validation using SubscriptionPlanVersionRepository
        // For now, we assume version exists and is validated at controller level
    }

    /**
     * Copy features from version to owner subscription
     */
    private void copyFeaturesFromVersionToOwner(
            OwnerSubscription subscription,
            SubscriptionPlanVersion version
    ) {
        log.debug("Copying features from version to owner - subscriptionId: {}, versionId: {}", 
                  subscription.getOwnerSubscriptionId(), version.getVersionId());

        List<SubscriptionVersionFeature> versionFeatures = versionFeatureRepository
                .findByVersionVersionId(version.getVersionId());

        List<OwnerSubscriptionFeature> ownerFeatures = versionFeatures.stream()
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

        ownerSubscriptionFeatureRepository.saveAll(ownerFeatures);
        log.debug("Copied {} features to owner subscription", ownerFeatures.size());
    }

    /**
     * Initialize usage counters for all features
     */
    private void initializeUsageCounters(User owner, SubscriptionPlanVersion version) {
        log.debug("Initializing usage counters - ownerId: {}, versionId: {}", 
                  owner.getUserId(), version.getVersionId());

        List<SubscriptionVersionFeature> versionFeatures = versionFeatureRepository
                .findByVersionVersionId(version.getVersionId());

        List<OwnerFeatureUsage> usageRecords = versionFeatures.stream()
                .map(vf -> OwnerFeatureUsage.builder()
                        .owner(owner)
                        .featureCode(vf.getFeatureCode())
                        .usedValue(0L)
                        .build())
                .collect(Collectors.toList());

        featureUsageRepository.saveAll(usageRecords);
        log.debug("Initialized {} usage counters", usageRecords.size());
    }

    /**
     * Lock version to prevent modifications after owner assignment
     */
    private void lockVersion(SubscriptionPlanVersion version) {
        version.setIsLocked(true);
        // TODO: Save version using SubscriptionPlanVersionRepository
        log.debug("Version locked - versionId: {}", version.getVersionId());
    }

    /**
     * Calculate next renewal date based on billing cycle
     */
    private LocalDate calculateNextRenewalDate(LocalDate startDate, String billingCycle) {
        if ("MONTHLY".equals(billingCycle)) {
            return startDate.plusMonths(1);
        } else if ("ANNUAL".equals(billingCycle)) {
            return startDate.plusYears(1);
        } else if ("QUARTERLY".equals(billingCycle)) {
            return startDate.plusMonths(3);
        } else if ("SEMI_ANNUAL".equals(billingCycle)) {
            return startDate.plusMonths(6);
        }
        return startDate.plusMonths(1); // Default to monthly
    }

    /**
     * Calculate subscription end date based on billing cycle
     */
    private LocalDateTime calculateEndDate(LocalDateTime startDate, String billingCycle) {
        LocalDate nextRenewal = calculateNextRenewalDate(startDate.toLocalDate(), billingCycle);
        return nextRenewal.atStartOfDay();
    }
}
