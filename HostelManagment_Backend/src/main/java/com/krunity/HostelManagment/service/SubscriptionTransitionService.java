package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.SubscriptionTransitionDto;
import com.krunity.HostelManagment.enums.SubscriptionStatus;
import com.krunity.HostelManagment.exception.DuplicateSubscriptionException;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.exception.ValidationException;
import com.krunity.HostelManagment.model.OwnerSubscription;
import com.krunity.HostelManagment.model.OwnerSubscriptionFeature;
import com.krunity.HostelManagment.model.SubscriptionPendingTransition;
import com.krunity.HostelManagment.model.SubscriptionPlanVersion;
import com.krunity.HostelManagment.repository.OwnerFeatureUsageRepository;
import com.krunity.HostelManagment.repository.OwnerSubscriptionFeatureRepository;
import com.krunity.HostelManagment.repository.OwnerSubscriptionRepository;
import com.krunity.HostelManagment.repository.SubscriptionPendingTransitionRepository;
import com.krunity.HostelManagment.repository.SubscriptionPlanVersionRepository;
import com.krunity.HostelManagment.repository.SubscriptionVersionFeatureRepository;
import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/** Handles payment-safe upgrades and next-renewal downgrades. */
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
    private final SubscriptionPlanVersionRepository versionRepository;

    public SubscriptionTransitionService(OwnerSubscriptionRepository subscriptionRepository,
                                         SubscriptionPendingTransitionRepository pendingTransitionRepository,
                                         SubscriptionVersionFeatureRepository versionFeatureRepository,
                                         OwnerSubscriptionFeatureRepository ownerSubscriptionFeatureRepository,
                                         OwnerFeatureUsageRepository featureUsageRepository,
                                         SubscriptionAuditTrailService auditService,
                                         SubscriptionPlanVersionRepository versionRepository) {
        this.subscriptionRepository = subscriptionRepository;
        this.pendingTransitionRepository = pendingTransitionRepository;
        this.versionFeatureRepository = versionFeatureRepository;
        this.ownerSubscriptionFeatureRepository = ownerSubscriptionFeatureRepository;
        this.featureUsageRepository = featureUsageRepository;
        this.auditService = auditService;
        this.versionRepository = versionRepository;
    }

    @Transactional(readOnly = true)
    public List<SubscriptionTransitionDto.TransitionOptionDto> getEligibleOptions(UUID ownerId, String type) {
        OwnerSubscription current = getActiveSubscription(ownerId);
        boolean upgrade = "UPGRADE".equalsIgnoreCase(type);
        if (!upgrade && !"DOWNGRADE".equalsIgnoreCase(type)) {
            throw new ValidationException("Transition type must be UPGRADE or DOWNGRADE");
        }
        BigDecimal currentPrice = priceForCycle(current.getVersion(), current.getBillingCycle());
        return versionRepository.findByIsCurrentTrueAndPlan_IsActiveTrue().stream()
                .filter(version -> !version.getVersionId().equals(current.getVersion().getVersionId()))
                .filter(version -> BillingCyclePricing.isAvailable(version, current.getBillingCycle()))
                .filter(version -> upgrade
                        ? priceForCycle(version, current.getBillingCycle()).compareTo(currentPrice) > 0
                        : priceForCycle(version, current.getBillingCycle()).compareTo(currentPrice) < 0)
                .map(version -> SubscriptionTransitionDto.TransitionOptionDto.builder()
                        .versionId(version.getVersionId()).planId(version.getPlan().getPlanId())
                        .planName(version.getPlan().getPlanName()).description(version.getPlan().getDescription())
                        .priceMonthly(version.getPriceMonthly()).priceQuarterly(version.getPriceQuarterly())
                        .priceAnnually(version.getPriceAnnually()).build())
                .toList();
    }

    /** Retained for the registration/recovery payment flow, which must reject duplicate purchases. */
    public void validateDuplicatePurchase(UUID ownerId, UUID targetVersionId) {
        subscriptionRepository.findByOwner_UserIdAndIsActiveTrue(ownerId).ifPresent(current -> {
            SubscriptionPlanVersion target = getPurchasableVersion(targetVersionId);
            if (current.getVersion().getPlan().getPlanId().equals(target.getPlan().getPlanId())
                    || priceForCycle(current.getVersion(), current.getBillingCycle())
                    .compareTo(priceForCycle(target, current.getBillingCycle())) == 0) {
                throw new DuplicateSubscriptionException("Owner already has this subscription tier");
            }
        });
    }

    @Transactional(readOnly = true)
    public SubscriptionTransitionDto.UpgradeQuoteResponse quoteUpgrade(UUID ownerId, UUID targetVersionId) {
        OwnerSubscription current = getActiveSubscription(ownerId);
        SubscriptionPlanVersion target = getPurchasableVersion(targetVersionId);
        validateDirection(current, target, true);
        ProrationQuote quote = calculateProration(current, target);
        return SubscriptionTransitionDto.UpgradeQuoteResponse.builder()
                .fromVersionId(current.getVersion().getVersionId()).toVersionId(target.getVersionId())
                .fromPlanName(current.getVersion().getPlan().getPlanName()).toPlanName(target.getPlan().getPlanName())
                .billingCycle(current.getBillingCycle()).billingPeriodStart(quote.periodStart())
                .nextRenewalDate(current.getNextRenewalDate()).periodDays(quote.periodDays()).remainingDays(quote.remainingDays())
                .currentPlanCredit(quote.currentPlanCredit()).newPlanCharge(quote.newPlanCharge())
                .amountDueNow(quote.amountDueNow()).nextRenewalAmount(priceForCycle(target, current.getBillingCycle()))
                .currency("INR").build();
    }

    /** Creates a payment intent but leaves the owner's current plan unchanged. */
    public UpgradeResult beginUpgrade(UUID ownerId, UUID targetVersionId, String reason) {
        OwnerSubscription current = getActiveSubscriptionForUpdate(ownerId);
        SubscriptionPlanVersion target = getPurchasableVersion(targetVersionId);
        validateDirection(current, target, true);
        ProrationQuote quote = calculateProration(current, target);
        var existing = pendingTransitionRepository.findPendingUpgradeByOwnerSubscriptionId(current.getOwnerSubscriptionId());
        if (existing.isPresent()) {
            SubscriptionPendingTransition transition = existing.get();
            if (!transition.getToVersion().getVersionId().equals(targetVersionId)) {
                throw new ValidationException("You already have an upgrade awaiting payment for another plan.");
            }
            return UpgradeResult.builder().pendingTransitionId(transition.getTransitionId())
                    .subscriptionId(current.getOwnerSubscriptionId()).fromVersionId(current.getVersion().getVersionId())
                    .toVersionId(target.getVersionId()).chargeAmount(quote.amountDueNow()).build();
        }
        SubscriptionPendingTransition transition = pendingTransitionRepository.save(SubscriptionPendingTransition.builder()
                .ownerSubscription(current).owner(current.getOwner()).transitionType("UPGRADE")
                .fromVersion(current.getVersion()).toVersion(target).scheduledDate(LocalDate.now())
                .status("PENDING_PAYMENT").reason(normalizeReason(reason)).build());
        auditService.logTransition(current.getOwnerSubscriptionId(), ownerId, "UPGRADE_PAYMENT_PENDING",
                current.getVersion().getVersionId(), target.getVersionId(),
                priceForCycle(current.getVersion(), current.getBillingCycle()),
                priceForCycle(target, current.getBillingCycle()), quote.amountDueNow(),
                normalizeReason(reason), "OWNER");
        return UpgradeResult.builder().pendingTransitionId(transition.getTransitionId())
                .subscriptionId(current.getOwnerSubscriptionId()).fromVersionId(current.getVersion().getVersionId())
                .toVersionId(target.getVersionId()).chargeAmount(quote.amountDueNow()).build();
    }

    /** Applies an upgrade only after the payment service has verified its gateway signature. */
    public OwnerSubscription completePaidUpgrade(UUID ownerId, UUID transitionId, BigDecimal paidAmount, String paymentReference) {
        SubscriptionPendingTransition transition = pendingTransitionRepository.findById(transitionId)
                .orElseThrow(() -> new NotFoundException("Upgrade transition not found"));
        if (!transition.getOwner().getUserId().equals(ownerId)) throw new ValidationException("This upgrade does not belong to the current owner");
        if (!"UPGRADE".equals(transition.getTransitionType()) || !"PENDING_PAYMENT".equals(transition.getStatus())) {
            throw new ValidationException("This upgrade is no longer awaiting payment");
        }
        OwnerSubscription subscription = transition.getOwnerSubscription();
        if (!Boolean.TRUE.equals(subscription.getIsActive()) || subscription.getStatus() != SubscriptionStatus.ACTIVE) {
            throw new ValidationException("The current subscription is no longer eligible for upgrade");
        }
        SubscriptionPlanVersion target = getPurchasableVersion(transition.getToVersion().getVersionId());
        validateDirection(subscription, target, true);
        SubscriptionPlanVersion from = subscription.getVersion();
        subscription.setVersion(target);
        subscription.setPricePaid(priceForCycle(target, subscription.getBillingCycle()));
        subscriptionRepository.save(subscription);
        replaceEntitlements(subscription, target);
        transition.setStatus("APPLIED");
        transition.setAppliedAt(LocalDateTime.now());
        pendingTransitionRepository.save(transition);
        auditService.logTransition(subscription.getOwnerSubscriptionId(), ownerId, "UPGRADED",
                from.getVersionId(), target.getVersionId(), priceForCycle(from, subscription.getBillingCycle()),
                priceForCycle(target, subscription.getBillingCycle()), paidAmount,
                normalizeReason(transition.getReason()) + " (payment: " + paymentReference + ")", "PAYMENT_GATEWAY");
        return subscription;
    }

    public PendDowngradeResult pendDowngrade(UUID ownerId, UUID targetVersionId, String reason) {
        OwnerSubscription current = getActiveSubscription(ownerId);
        SubscriptionPlanVersion target = getPurchasableVersion(targetVersionId);
        validateDirection(current, target, false);
        if (pendingTransitionRepository.findPendingByOwnerSubscriptionId(current.getOwnerSubscriptionId()).isPresent()) {
            throw new ValidationException("You already have a pending downgrade. Cancel it before choosing another plan.");
        }
        SubscriptionPendingTransition pending = pendingTransitionRepository.save(SubscriptionPendingTransition.builder()
                .ownerSubscription(current).owner(current.getOwner()).transitionType("DOWNGRADE")
                .fromVersion(current.getVersion()).toVersion(target).scheduledDate(current.getNextRenewalDate())
                .status("PENDING").reason(normalizeReason(reason)).build());
        auditService.logTransition(current.getOwnerSubscriptionId(), ownerId, "DOWNGRADE_SCHEDULED",
                current.getVersion().getVersionId(), target.getVersionId(),
                priceForCycle(current.getVersion(), current.getBillingCycle()), priceForCycle(target, current.getBillingCycle()),
                null, normalizeReason(reason), "OWNER");
        return PendDowngradeResult.builder().pendingTransitionId(pending.getTransitionId())
                .fromVersionId(current.getVersion().getVersionId()).toVersionId(target.getVersionId())
                .scheduledDate(pending.getScheduledDate()).createdAt(LocalDateTime.now()).build();
    }

    /**
     * Creates one checkout for the next paid period.  The active subscription is deliberately
     * untouched until that checkout is verified, and the change is then applied at renewal.
     */
    public BillingCycleChangeResult beginBillingCycleChange(UUID ownerId, String requestedCycle) {
        OwnerSubscription current = getActiveSubscriptionForUpdate(ownerId);
        String targetCycle = BillingCyclePricing.normalize(requestedCycle);
        String currentCycle = BillingCyclePricing.normalize(current.getBillingCycle());
        if (targetCycle.equals(currentCycle)) throw new ValidationException("This billing cycle is already active");
        BigDecimal targetPrice = priceForCycle(current.getVersion(), targetCycle);
        LocalDate scheduledDate = current.getNextRenewalDate();
        if (scheduledDate == null || !scheduledDate.isAfter(LocalDate.now())) {
            throw new ValidationException("The current subscription has no valid renewal date for a billing-cycle change");
        }
        var existing = pendingTransitionRepository.findPendingBillingCycleChangeByOwnerSubscriptionId(current.getOwnerSubscriptionId());
        if (existing.isPresent()) {
            SubscriptionPendingTransition transition = existing.get();
            if ("PENDING".equals(transition.getStatus())) {
                throw new ValidationException("A paid billing-cycle change is already scheduled for " + transition.getScheduledDate());
            }
            if (!targetCycle.equals(transition.getToBillingCycle())) {
                throw new ValidationException("A billing-cycle change is already awaiting payment. Complete or cancel it before choosing another cycle.");
            }
            return BillingCycleChangeResult.builder().pendingTransitionId(transition.getTransitionId())
                    .subscriptionId(current.getOwnerSubscriptionId()).fromBillingCycle(currentCycle).toBillingCycle(targetCycle)
                    .scheduledDate(scheduledDate).chargeAmount(targetPrice).build();
        }
        SubscriptionPendingTransition transition = pendingTransitionRepository.save(SubscriptionPendingTransition.builder()
                .ownerSubscription(current).owner(current.getOwner()).transitionType("BILLING_CYCLE_CHANGE")
                .fromVersion(current.getVersion()).toVersion(current.getVersion()).fromBillingCycle(currentCycle)
                .toBillingCycle(targetCycle).scheduledDate(scheduledDate).status("PENDING_PAYMENT")
                .reason("Requested by owner").build());
        auditService.logTransition(current.getOwnerSubscriptionId(), ownerId, "BILLING_CYCLE_CHANGE_PAYMENT_PENDING",
                current.getVersion().getVersionId(), current.getVersion().getVersionId(),
                priceForCycle(current.getVersion(), currentCycle), targetPrice, targetPrice,
                currentCycle + " to " + targetCycle + " effective " + scheduledDate, "OWNER");
        return BillingCycleChangeResult.builder().pendingTransitionId(transition.getTransitionId())
                .subscriptionId(current.getOwnerSubscriptionId()).fromBillingCycle(currentCycle).toBillingCycle(targetCycle)
                .scheduledDate(scheduledDate).chargeAmount(targetPrice).build();
    }

    /** Called only after gateway signature validation; period ownership remains unchanged until renewal. */
    public void completePaidBillingCycleChange(UUID ownerId, UUID transitionId, BigDecimal paidAmount, String paymentReference) {
        SubscriptionPendingTransition transition = pendingTransitionRepository.findById(transitionId)
                .orElseThrow(() -> new NotFoundException("Billing-cycle transition not found"));
        if (!transition.getOwner().getUserId().equals(ownerId) || !"BILLING_CYCLE_CHANGE".equals(transition.getTransitionType())
                || !"PENDING_PAYMENT".equals(transition.getStatus())) {
            throw new ValidationException("This billing-cycle change is no longer awaiting payment");
        }
        transition.setStatus("PENDING");
        pendingTransitionRepository.save(transition);
        OwnerSubscription subscription = transition.getOwnerSubscription();
        auditService.logTransition(subscription.getOwnerSubscriptionId(), ownerId, "BILLING_CYCLE_CHANGE_SCHEDULED",
                subscription.getVersion().getVersionId(), subscription.getVersion().getVersionId(), subscription.getPricePaid(), paidAmount,
                paidAmount, transition.getFromBillingCycle() + " to " + transition.getToBillingCycle()
                        + " paid; effective " + transition.getScheduledDate() + " (payment: " + paymentReference + ")", "PAYMENT_GATEWAY");
    }

    public void cancelPendingDowngrade(UUID ownerId, UUID transitionId, String reason) {
        SubscriptionPendingTransition transition = pendingTransitionRepository.findById(transitionId)
                .orElseThrow(() -> new NotFoundException("Pending transition not found"));
        if (!transition.getOwner().getUserId().equals(ownerId)) throw new ValidationException("This pending transition does not belong to the current owner");
        if (!("DOWNGRADE".equals(transition.getTransitionType()) || "BILLING_CYCLE_CHANGE".equals(transition.getTransitionType()))
                || !"PENDING".equals(transition.getStatus())) {
            throw new ValidationException("Only a pending subscription change can be cancelled");
        }
        transition.setStatus("CANCELLED");
        transition.setReason(normalizeReason(reason));
        pendingTransitionRepository.save(transition);
        auditService.logTransition(transition.getOwnerSubscription().getOwnerSubscriptionId(), ownerId, "DOWNGRADE_CANCELLED",
                transition.getFromVersion().getVersionId(), transition.getToVersion().getVersionId(), null, null, null,
                transition.getReason(), "OWNER");
    }

    /** Replaces grants and usage counters whenever a version takes effect. */
    public void replaceEntitlements(OwnerSubscription subscription, SubscriptionPlanVersion version) {
        ownerSubscriptionFeatureRepository.deleteByOwnerSubscription_OwnerSubscriptionId(subscription.getOwnerSubscriptionId());
        // The feature table has a unique key on subscription and feature code.
        // Flush the delete before queueing the replacement rows so Hibernate
        // cannot insert the new snapshot ahead of the old-row removal.
        ownerSubscriptionFeatureRepository.flush();
        List<OwnerSubscriptionFeature> features = versionFeatureRepository.findByVersionVersionId(version.getVersionId()).stream()
                .map(feature -> OwnerSubscriptionFeature.builder().ownerSubscription(subscription)
                        .featureCode(feature.getFeatureCode()).featureName(feature.getFeatureName())
                        .valueType(feature.getValueType()).isIncluded(feature.getIsIncluded())
                        .limitValue(feature.getLimitValue()).isCustomized(false).build()).toList();
        ownerSubscriptionFeatureRepository.saveAll(features);
        featureUsageRepository.deleteByOwner_UserId(subscription.getOwner().getUserId());
    }

    private OwnerSubscription getActiveSubscription(UUID ownerId) {
        return subscriptionRepository.findByOwner_UserIdAndIsActiveTrue(ownerId)
                .filter(subscription -> subscription.getStatus() == SubscriptionStatus.ACTIVE)
                .orElseThrow(() -> new NotFoundException("An active subscription is required to change plans"));
    }

    private OwnerSubscription getActiveSubscriptionForUpdate(UUID ownerId) {
        OwnerSubscription active = getActiveSubscription(ownerId);
        return subscriptionRepository.findByIdForUpdate(active.getOwnerSubscriptionId())
                .filter(subscription -> subscription.getOwner().getUserId().equals(ownerId)
                        && subscription.getStatus() == SubscriptionStatus.ACTIVE
                        && Boolean.TRUE.equals(subscription.getIsActive()))
                .orElseThrow(() -> new NotFoundException("An active subscription is required to change plans"));
    }

    private SubscriptionPlanVersion getPurchasableVersion(UUID versionId) {
        SubscriptionPlanVersion version = versionRepository.findById(versionId)
                .orElseThrow(() -> new NotFoundException("Subscription plan version not found"));
        if (!Boolean.TRUE.equals(version.getIsCurrent()) || !Boolean.TRUE.equals(version.getPlan().getIsActive())) {
            throw new ValidationException("The selected subscription plan is no longer available");
        }
        return version;
    }

    private void validateDirection(OwnerSubscription current, SubscriptionPlanVersion target, boolean upgrade) {
        if (current.getVersion().getVersionId().equals(target.getVersionId())) throw new ValidationException("The selected plan is already active");
        int comparison = priceForCycle(target, current.getBillingCycle()).compareTo(priceForCycle(current.getVersion(), current.getBillingCycle()));
        if ((upgrade && comparison <= 0) || (!upgrade && comparison >= 0)) {
            throw new ValidationException(upgrade ? "Target plan must cost more than the current plan" : "Target plan must cost less than the current plan");
        }
    }

    private ProrationQuote calculateProration(OwnerSubscription current, SubscriptionPlanVersion target) {
        LocalDate today = LocalDate.now();
        LocalDate renewal = current.getNextRenewalDate();
        if (renewal == null || !renewal.isAfter(today)) throw new ValidationException("The current subscription has no valid renewal date for an upgrade");
        LocalDate start = current.getCurrentBillingPeriodStart() == null ? today : current.getCurrentBillingPeriodStart();
        long periodDays = Math.max(1, ChronoUnit.DAYS.between(start, renewal));
        long remainingDays = Math.max(1, ChronoUnit.DAYS.between(today, renewal));
        BigDecimal multiplier = BigDecimal.valueOf(remainingDays).divide(BigDecimal.valueOf(periodDays), 8, RoundingMode.HALF_UP);
        BigDecimal currentCredit = priceForCycle(current.getVersion(), current.getBillingCycle())
                .multiply(multiplier).setScale(2, RoundingMode.HALF_UP);
        BigDecimal newCharge = priceForCycle(target, current.getBillingCycle())
                .multiply(multiplier).setScale(2, RoundingMode.HALF_UP);
        return new ProrationQuote(start, periodDays, remainingDays, currentCredit, newCharge,
                newCharge.subtract(currentCredit).setScale(2, RoundingMode.HALF_UP));
    }

    private BigDecimal priceForCycle(SubscriptionPlanVersion version, String billingCycle) {
        return BillingCyclePricing.priceFor(version, billingCycle);
    }

    private String normalizeReason(String reason) { return reason == null || reason.isBlank() ? "Requested by owner" : reason.trim(); }

    private record ProrationQuote(LocalDate periodStart, long periodDays, long remainingDays,
                                  BigDecimal currentPlanCredit, BigDecimal newPlanCharge, BigDecimal amountDueNow) { }

    @Data @Builder public static class UpgradeResult {
        private UUID pendingTransitionId; private UUID subscriptionId; private UUID fromVersionId; private UUID toVersionId; private BigDecimal chargeAmount;
    }
    @Data @Builder public static class PendDowngradeResult {
        private UUID pendingTransitionId; private UUID fromVersionId; private UUID toVersionId; private LocalDate scheduledDate; private LocalDateTime createdAt;
    }
    @Data @Builder public static class BillingCycleChangeResult {
        private UUID pendingTransitionId; private UUID subscriptionId; private String fromBillingCycle; private String toBillingCycle;
        private LocalDate scheduledDate; private BigDecimal chargeAmount;
    }
}
