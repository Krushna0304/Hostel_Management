package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.exception.QuotaExceededException;
import com.krunity.HostelManagment.model.OwnerFeatureUsage;
import com.krunity.HostelManagment.model.OwnerSubscriptionFeature;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.OwnerFeatureUsageRepository;
import com.krunity.HostelManagment.repository.OwnerSubscriptionFeatureRepository;
import com.krunity.HostelManagment.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Feature Usage Service
 * Manages real-time usage tracking and quota enforcement
 * Hybrid approach: real-time counters + periodic reconciliation
 */
@Service
@Slf4j
@Transactional
public class FeatureUsageService {

    private final OwnerFeatureUsageRepository usageRepository;
    private final OwnerSubscriptionFeatureRepository subscriptionFeatureRepository;
    private final OwnerSubscriptionService subscriptionService;
    private final UserRepository userRepository;

    public FeatureUsageService(
            OwnerFeatureUsageRepository usageRepository,
            OwnerSubscriptionFeatureRepository subscriptionFeatureRepository,
            OwnerSubscriptionService subscriptionService,
            UserRepository userRepository
    ) {
        this.usageRepository = usageRepository;
        this.subscriptionFeatureRepository = subscriptionFeatureRepository;
        this.subscriptionService = subscriptionService;
        this.userRepository = userRepository;
    }

    // ==================== USAGE TRACKING ====================

    /**
     * Increment usage for a feature
     * Atomically increments counter
     */
    public long incrementUsage(UUID ownerId, String featureCode, long delta) {
        log.debug("Incrementing usage - ownerId: {}, featureCode: {}, delta: {}", 
                  ownerId, featureCode, delta);

        OwnerFeatureUsage usage = usageRepository
                .findByOwnerIdAndFeatureCode(ownerId, featureCode)
                .orElseGet(() -> {
                    User owner = userRepository.findById(ownerId)
                            .orElseThrow(() -> new NotFoundException("Owner not found"));
                    return OwnerFeatureUsage.builder()
                            .owner(owner)
                            .featureCode(featureCode)
                            .usedValue(0L)
                            .build();
                });

        usage.setUsedValue(usage.getUsedValue() + delta);
        usage = usageRepository.save(usage);

        log.debug("Usage incremented - ownerId: {}, featureCode: {}, newValue: {}", 
                  ownerId, featureCode, usage.getUsedValue());

        return usage.getUsedValue();
    }

    /**
     * Decrement usage for a feature (for deletions)
     */
    public long decrementUsage(UUID ownerId, String featureCode, long delta) {
        log.debug("Decrementing usage - ownerId: {}, featureCode: {}, delta: {}", 
                  ownerId, featureCode, delta);

        OwnerFeatureUsage usage = usageRepository
                .findByOwnerIdAndFeatureCode(ownerId, featureCode)
                .orElseThrow(() -> new NotFoundException("Usage record not found"));

        usage.setUsedValue(Math.max(0L, usage.getUsedValue() - delta));
        usage = usageRepository.save(usage);

        log.debug("Usage decremented - ownerId: {}, featureCode: {}, newValue: {}", 
                  ownerId, featureCode, usage.getUsedValue());

        return usage.getUsedValue();
    }

    /**
     * Get current usage for a feature
     */
    @Transactional(readOnly = true)
    public long getUsage(UUID ownerId, String featureCode) {
        log.debug("Fetching usage - ownerId: {}, featureCode: {}", ownerId, featureCode);

        return usageRepository
                .findByOwnerIdAndFeatureCode(ownerId, featureCode)
                .map(OwnerFeatureUsage::getUsedValue)
                .orElse(0L);
    }

    /**
     * Get feature limit (handle customization)
     * Returns null if feature not found or unlimited
     */
   @Transactional(readOnly = true)
    public Long getLimit(UUID ownerId, String featureCode) {

        log.debug("Fetching limit - ownerId: {}, featureCode: {}", ownerId, featureCode);

        try {
            return subscriptionFeatureRepository
                    .findByOwnerSubscriptionIdAndFeatureCode(
                            subscriptionService.getActiveSubscription(ownerId).getOwnerSubscriptionId(),
                            featureCode
                    )
                    .map(OwnerSubscriptionFeature::getLimitValue)
                    .orElse(null);

        } catch (NotFoundException e) {
            log.warn("Cannot determine limit - feature or subscription not found", e);
            return null;
        }
    }

    /**
     * Get usage percentage of limit
     */
    @Transactional(readOnly = true)
    public int getUsagePercentage(UUID ownerId, String featureCode) {
        log.debug("Fetching usage percentage - ownerId: {}, featureCode: {}", ownerId, featureCode);

        long used = getUsage(ownerId, featureCode);
        Long limit = getLimit(ownerId, featureCode);

        if (limit == null || limit == 0L) {
            return 0; // Unlimited
        }

        int percentage = (int) ((used * 100L) / limit);
        return Math.min(percentage, 100);
    }

    // ==================== QUOTA ENFORCEMENT ====================

    /**
     * Check if owner can use requested amount of feature
     * Returns false if it would exceed limit
     */
    @Transactional(readOnly = true)
    public boolean canUse(UUID ownerId, String featureCode, long requestedAmount) {
        log.debug("Checking quota - ownerId: {}, featureCode: {}, requested: {}", 
                  ownerId, featureCode, requestedAmount);

        Long limit = getLimit(ownerId, featureCode);

        // Unlimited feature
        if (limit == null || limit == 0L) {
            log.debug("Feature is unlimited - featureCode: {}", featureCode);
            return true;
        }

        long currentUsage = getUsage(ownerId, featureCode);
        long totalAfterRequest = currentUsage + requestedAmount;

        boolean canUse = totalAfterRequest <= limit;
        log.debug("Quota check result - featureCode: {}, current: {}, requested: {}, limit: {}, canUse: {}", 
                  featureCode, currentUsage, requestedAmount, limit, canUse);

        return canUse;
    }

    /**
     * Enforce quota limit - throws exception if exceeded
     * MUST be called before allowing resource creation
     */
    public void enforceLimit(UUID ownerId, String featureCode, long requestedAmount) {
        log.info("Enforcing quota limit - ownerId: {}, featureCode: {}, requested: {}", 
                 ownerId, featureCode, requestedAmount);

        Long limit = getLimit(ownerId, featureCode);

        // Unlimited feature
        if (limit == null || limit == 0L) {
            log.debug("Feature unlimited, quota check passed - featureCode: {}", featureCode);
            return;
        }

        long currentUsage = getUsage(ownerId, featureCode);
        long totalAfterRequest = currentUsage + requestedAmount;

        if (totalAfterRequest > limit) {
            log.warn("Quota exceeded - ownerId: {}, featureCode: {}, current: {}, limit: {}, requested: {}", 
                     ownerId, featureCode, currentUsage, limit, requestedAmount);
            throw new QuotaExceededException(featureCode, currentUsage, limit, requestedAmount);
        }

        log.debug("Quota check passed - featureCode: {}, usage: {}/{}", 
                  featureCode, totalAfterRequest, limit);
    }

    /**
     * Check if feature is enabled (included in subscription)
     */
    @Transactional(readOnly = true)
    public boolean isFeatureEnabled(UUID ownerId, String featureCode) {
        log.debug("Checking if feature enabled - ownerId: {}, featureCode: {}", ownerId, featureCode);

        return subscriptionService.isFeatureEnabled(ownerId, featureCode);
    }

    // ==================== RECONCILIATION ====================

    /**
     * Reconcile usage with actual domain data
     * Called periodically to correct counters
     * TODO: Implement actual queries to domain models
     */
    @Transactional
    public void reconcileUsage(UUID ownerId) {
        log.info("Reconciling usage for owner - ownerId: {}", ownerId);

        // TODO: Query actual counts from domain:
        // - SELECT COUNT(*) FROM hostels WHERE owner_id = ?
        // - SELECT COUNT(*) FROM users WHERE owner_id = ?
        // - SELECT COUNT(*) FROM rooms WHERE owner_id = ?
        // - SELECT COUNT(*) FROM tenants WHERE owner_id = ?
        // - Calculate storage used (if applicable)
        // - Calculate API calls (if tracking)

        // For now, this is a stub
        log.debug("Usage reconciliation completed - ownerId: {}", ownerId);
    }

    /**
     * Reset all usage counters for owner (on subscription change)
     */
    @Transactional
    public void resetUsageCounters(UUID ownerId) {
        log.info("Resetting all usage counters - ownerId: {}", ownerId);

        usageRepository.deleteByOwner_UserId(ownerId);

        log.debug("Usage counters reset - ownerId: {}", ownerId);
    }

    /**
     * Reset specific feature usage to 0
     */
    @Transactional
    public void resetFeatureUsage(UUID ownerId, String featureCode) {
        log.info("Resetting feature usage - ownerId: {}, featureCode: {}", ownerId, featureCode);

        Optional<OwnerFeatureUsage> usage = usageRepository
                .findByOwnerIdAndFeatureCode(ownerId, featureCode);

        usage.ifPresent(u -> {
            u.setUsedValue(0L);
            usageRepository.save(u);
            log.debug("Feature usage reset - ownerId: {}, featureCode: {}", ownerId, featureCode);
        });
    }

    // ==================== BATCH OPERATIONS ====================

    /**
     * Get all usage records for owner
     */
    @Transactional(readOnly = true)
    public List<OwnerFeatureUsage> getAllUsage(UUID ownerId) {
        log.debug("Fetching all usage for owner - ownerId: {}", ownerId);
        return usageRepository.findByOwnerId(ownerId);
    }

    /**
     * Get only active usage (where usedValue > 0)
     */
    @Transactional(readOnly = true)
    public List<OwnerFeatureUsage> getActiveUsage(UUID ownerId) {
        log.debug("Fetching active usage for owner - ownerId: {}", ownerId);
        return usageRepository.findActiveUsageByOwnerId(ownerId);
    }

    /**
     * Get usage with limits (for dashboard)
     */
    @Transactional(readOnly = true)
    public List<UsageWithLimitDto> getUsageWithLimits(UUID ownerId) {
        log.debug("Fetching usage with limits for owner - ownerId: {}", ownerId);

        List<OwnerFeatureUsage> allUsage = getAllUsage(ownerId);

        return allUsage.stream()
                .map(usage -> {
                    Long limit = getLimit(ownerId, usage.getFeatureCode());
                    int percentage = getUsagePercentage(ownerId, usage.getFeatureCode());
                    return UsageWithLimitDto.builder()
                            .featureCode(usage.getFeatureCode())
                            .usedValue(usage.getUsedValue())
                            .limitValue(limit)
                            .usagePercentage(percentage)
                            .isUnlimited(limit == null || limit == 0L)
                            .build();
                })
                .toList();
    }

    // ==================== RESULT DTOs ====================

    /**
     * Usage with limit information (for dashboard display)
     */
    @lombok.Data
    @lombok.Builder
    public static class UsageWithLimitDto {
        private String featureCode;
        private long usedValue;
        private Long limitValue;
        private int usagePercentage;
        private boolean isUnlimited;
    }
}
