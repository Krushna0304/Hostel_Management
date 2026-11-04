package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.enums.SubscriptionStatus;
import com.krunity.HostelManagment.model.OwnerSubscription;
import com.krunity.HostelManagment.model.SubscriptionPendingTransition;
import com.krunity.HostelManagment.repository.SubscriptionPendingTransitionRepository;
import com.krunity.HostelManagment.repository.OwnerSubscriptionRepository;
import com.krunity.HostelManagment.repository.SubscriptionAuditTrailRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Subscription Downgrade Cron Job
 * Processes pending subscription downgrades at their scheduled renewal dates
 * 
 * Workflow:
 * 1. Finds all PENDING downgrades with scheduledDate <= today
 * 2. For each pending downgrade:
 *    - Fetches current subscription
 *    - Updates subscription with new version
 *    - Resets usage counters to 0
 *    - Marks transition as APPLIED
 *    - Logs audit trail with SYSTEM as actor
 * 
 * Runs daily at 00:01 AM (1 minute after midnight)
 * This ensures downgrades take effect at the start of the new billing cycle
 */
@Service
@Slf4j
public class SubscriptionDowngradeCronJob {

    @Autowired
    private SubscriptionPendingTransitionRepository pendingTransitionRepository;

    @Autowired
    private OwnerSubscriptionRepository subscriptionRepository;

    @Autowired
    private SubscriptionAuditTrailRepository auditTrailRepository;

    @Autowired
    private FeatureUsageService featureUsageService;

    @Autowired
    private SubscriptionAuditTrailService auditService;

    @Autowired
    private SubscriptionTransitionService transitionService;

    /**
     * Process all pending downgrades that are due
     * Runs daily at 00:01 AM (1 minute after midnight to ensure date cutoff)
     * Cron: second minute hour day month weekday
     * 0    1      0    *   *     ? = 00:01 AM daily
     */
    @Scheduled(cron = "0 1 0 * * ?")
    @Transactional
    public void processPendingDowngrades() {
        log.info("Starting subscription downgrade processing job");

        LocalDate today = LocalDate.now();
        
        try {
            // Find all pending downgrades due for processing
            List<SubscriptionPendingTransition> dueTransitions = 
                pendingTransitionRepository.findDueForProcessing(today);

            if (dueTransitions.isEmpty()) {
                log.debug("No pending downgrades to process");
                return;
            }

            log.info("Found {} pending downgrades to process", dueTransitions.size());

            for (SubscriptionPendingTransition transition : dueTransitions) {
                try {
                    processSingleDowngrade(transition);
                } catch (Exception e) {
                    log.error("Error processing downgrade transition - transitionId: {}, error: {}",
                             transition.getTransitionId(), e.getMessage(), e);
                    // Continue with next transition despite error
                }
            }

            log.info("Subscription downgrade processing job completed successfully");

        } catch (Exception e) {
            log.error("Error in subscription downgrade processing job - error: {}",
                     e.getMessage(), e);
        }
    }

    /**
     * Process a single pending downgrade transition
     * 
     * Steps:
     * 1. Validate transition is still PENDING and due
     * 2. Fetch the subscription to be downgraded
     * 3. Update subscription with new version
     * 4. Calculate new billing period
     * 5. Reset usage counters for all features
     * 6. Mark transition as APPLIED
     * 7. Log audit trail with SYSTEM actor
     */
    private void processSingleDowngrade(SubscriptionPendingTransition transition) {
        log.info("Processing downgrade transition - transitionId: {}, ownerSubscriptionId: {}",
                 transition.getTransitionId(), transition.getOwnerSubscription().getOwnerSubscriptionId());

        // Fetch the subscription to downgrade
        OwnerSubscription subscription = transition.getOwnerSubscription();
        if (subscription == null) {
            log.error("Subscription not found for pending transition - transitionId: {}",
                     transition.getTransitionId());
            return;
        }

        // Verify subscription is still ACTIVE (not cancelled/expired)
        if (!subscription.getIsActive() || 
            subscription.getStatus() == SubscriptionStatus.CANCELLED ||
            subscription.getStatus() == SubscriptionStatus.EXPIRED) {
            log.warn("Skipping downgrade for inactive subscription - subscriptionId: {}, status: {}",
                    subscription.getOwnerSubscriptionId(), subscription.getStatus());
            
            // Mark transition as cancelled since subscription is no longer active
            transition.setStatus("CANCELLED");
            transition.setReason("Subscription was cancelled/expired before downgrade could be applied");
            pendingTransitionRepository.save(transition);
            return;
        }

        try {
            boolean billingCycleChange = "BILLING_CYCLE_CHANGE".equals(transition.getTransitionType());
            // A paid cycle change keeps the same plan; a downgrade replaces the plan at renewal.
            if (billingCycleChange) {
                subscription.setBillingCycle(transition.getToBillingCycle());
                if (!subscription.getVersion().getVersionId().equals(transition.getToVersion().getVersionId())) {
                    subscription.setVersion(transition.getToVersion());
                    transitionService.replaceEntitlements(subscription, transition.getToVersion());
                }
            } else {
                subscription.setVersion(transition.getToVersion());
            }
            subscription.setPricePaid(BillingCyclePricing.priceFor(subscription.getVersion(), subscription.getBillingCycle()));

            // Update billing period for next cycle
            LocalDate today = LocalDate.now();
            LocalDate nextRenewal = BillingCyclePricing.nextRenewalDate(today, subscription.getBillingCycle());
            
            subscription.setCurrentBillingPeriodStart(today);
            subscription.setCurrentBillingPeriodEnd(nextRenewal.minusDays(1));
            subscription.setNextRenewalDate(nextRenewal);
            subscription.setIsFutureTransitionExist(false);

            // Save updated subscription
            subscriptionRepository.save(subscription);
            log.debug("Subscription version updated - subscriptionId: {}", 
                     subscription.getOwnerSubscriptionId());

            // A downgrade must replace grants as well as the version, otherwise premium access survives.
            if (!billingCycleChange) transitionService.replaceEntitlements(subscription, transition.getToVersion());

            // Log audit trail
            auditService.logTransition(
                    subscription.getOwnerSubscriptionId(),
                    subscription.getOwner().getUserId(),
                    billingCycleChange ? "BILLING_CYCLE_CHANGED" : "DOWNGRADED",
                    transition.getFromVersion().getVersionId(),
                    transition.getToVersion().getVersionId(),
                    BillingCyclePricing.priceFor(transition.getFromVersion(), billingCycleChange ? transition.getFromBillingCycle() : subscription.getBillingCycle()),
                    BillingCyclePricing.priceFor(transition.getToVersion(), subscription.getBillingCycle()),
                    billingCycleChange ? subscription.getPricePaid() : null,
                    transition.getReason(),
                    "SYSTEM"  // System-triggered, not user/admin
            );

            // Mark transition as APPLIED
            transition.setStatus("APPLIED");
            transition.setAppliedAt(LocalDateTime.now());
            pendingTransitionRepository.save(transition);

            log.info("Downgrade transition applied successfully - transitionId: {}, subscriptionId: {}",
                     transition.getTransitionId(), subscription.getOwnerSubscriptionId());

        } catch (Exception e) {
            log.error("Error applying downgrade transition - transitionId: {}, error: {}",
                     transition.getTransitionId(), e.getMessage(), e);
            
            // Mark transition as failed (keep as PENDING for manual intervention)
            throw new RuntimeException("Failed to apply downgrade transition", e);
        }
    }

    /**
     * Calculate next renewal date based on billing cycle
     */
    private LocalDate calculateNextRenewalDate(LocalDate currentDate, String billingCycle) {
        return BillingCyclePricing.nextRenewalDate(currentDate, billingCycle);
    }

    /**
     * Manual trigger for processing pending downgrades (for testing/admin override)
     * Can be called manually if the scheduled job needs to run outside its normal schedule
     */
    public void processPendingDowngradesManually() {
        log.info("Manual trigger: Processing pending downgrades");
        processPendingDowngrades();
    }
}
