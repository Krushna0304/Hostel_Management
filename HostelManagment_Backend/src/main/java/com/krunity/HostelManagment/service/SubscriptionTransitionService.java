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
import com.krunity.HostelManagment.repository.SubscriptionPaymentRepository;
import com.krunity.HostelManagment.enums.PaymentStatus;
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
    private final SubscriptionPaymentRepository paymentRepository;
    private final PaymentService paymentService;

    public SubscriptionTransitionService(OwnerSubscriptionRepository subscriptionRepository,
                                         SubscriptionPendingTransitionRepository pendingTransitionRepository,
                                         SubscriptionVersionFeatureRepository versionFeatureRepository,
                                         OwnerSubscriptionFeatureRepository ownerSubscriptionFeatureRepository,
                                         OwnerFeatureUsageRepository featureUsageRepository,
                                         SubscriptionAuditTrailService auditService,
                                         SubscriptionPlanVersionRepository versionRepository,
                                         SubscriptionPaymentRepository paymentRepository,
                                         PaymentService paymentService) {
        this.subscriptionRepository = subscriptionRepository;
        this.pendingTransitionRepository = pendingTransitionRepository;
        this.versionFeatureRepository = versionFeatureRepository;
        this.ownerSubscriptionFeatureRepository = ownerSubscriptionFeatureRepository;
        this.featureUsageRepository = featureUsageRepository;
        this.auditService = auditService;
        this.versionRepository = versionRepository;
        this.paymentRepository = paymentRepository;
        this.paymentService = paymentService;
    }

    @Transactional(readOnly = true)
    public List<SubscriptionTransitionDto.TransitionOptionDto> getEligibleOptions(UUID ownerId, String type) {
        return getChangeOptions(ownerId, type).options();
    }

    /**
     * Keeps the plan-picker response truthful: an option is not actionable while a
     * payment-backed subscription change is awaiting completion.  The existing
     * checkout must be resumed or cancelled instead of starting another one.
     */
    @Transactional(readOnly = true)
    public ChangeOptionsResult getChangeOptions(UUID ownerId, String type) {
        OwnerSubscription current = getActiveSubscription(ownerId);
        boolean upgrade = "UPGRADE".equalsIgnoreCase(type);
        if (!upgrade && !"DOWNGRADE".equalsIgnoreCase(type)) {
            throw new ValidationException("Transition type must be UPGRADE or DOWNGRADE");
        }
        boolean paymentPending = pendingTransitionRepository
                .findOpenByOwnerSubscriptionId(current.getOwnerSubscriptionId()).stream()
                .anyMatch(transition -> "PENDING_PAYMENT".equals(transition.getStatus()));
        if (paymentPending) {
            return new ChangeOptionsResult(List.of(), false,
                    "A subscription checkout is awaiting completion. Resume or cancel it before choosing another plan.");
        }
        BigDecimal currentPrice = priceForCycle(current.getVersion(), current.getBillingCycle());
        List<SubscriptionTransitionDto.TransitionOptionDto> options = versionRepository.findByIsCurrentTrueAndPlan_IsActiveTrue().stream()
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
        return new ChangeOptionsResult(options, true, null);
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
        OwnerSubscription current = getCurrentActiveSubscriptionForUpdate(ownerId);
        List<SubscriptionPendingTransition> open = pendingTransitionRepository.findOpenByOwnerSubscriptionIdForUpdate(current.getOwnerSubscriptionId());
        assertNoDifferentPendingPayment(open, "upgrade");
        SubscriptionPlanVersion target = getPurchasableVersion(targetVersionId);
        validateDirection(current, target, true);
        ProrationQuote quote = calculateProration(current, target);
        var existing = open.stream().filter(t -> "UPGRADE".equals(t.getTransitionType()) && "PENDING_PAYMENT".equals(t.getStatus())).findFirst();
        if (existing.isPresent()) {
            SubscriptionPendingTransition transition = existing.get();
            if (!transition.getToVersion().getVersionId().equals(targetVersionId)) {
                throw new ValidationException("You already have an upgrade awaiting payment for another plan.");
            }
            return UpgradeResult.builder().pendingTransitionId(transition.getTransitionId())
                    .subscriptionId(current.getOwnerSubscriptionId()).fromVersionId(current.getVersion().getVersionId())
                    .toVersionId(target.getVersionId()).chargeAmount(quote.amountDueNow()).build();
        }
        supersedeScheduledTransitions(open, ownerId, "Superseded by immediate upgrade request");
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

    public PendDowngradeResult pendDowngrade(UUID ownerId, UUID targetVersionId, String reason, String pendingResolution) {
        OwnerSubscription current = getCurrentActiveSubscriptionForUpdate(ownerId);
        List<SubscriptionPendingTransition> open = pendingTransitionRepository.findOpenByOwnerSubscriptionIdForUpdate(current.getOwnerSubscriptionId());
        assertNoConfirmedFutureTransition(current, open);
        assertNoPendingPayment(open, "downgrade");
        SubscriptionPlanVersion target = getPurchasableVersion(targetVersionId);
        validateDirection(current, target, false);
        SubscriptionPendingTransition scheduled = open.stream().filter(t -> "PENDING".equals(t.getStatus())).findFirst().orElse(null);
        String targetCycle = resolveDowngradeCycle(current, scheduled, pendingResolution);
        if (!BillingCyclePricing.isAvailable(target, targetCycle)) throw new ValidationException("The selected plan is not available with " + targetCycle + " billing");
        if (scheduled != null) supersede(scheduled, ownerId, "Superseded by a new downgrade request");
        SubscriptionPendingTransition pending = pendingTransitionRepository.save(SubscriptionPendingTransition.builder()
                .ownerSubscription(current).owner(current.getOwner()).transitionType("DOWNGRADE")
                .fromVersion(current.getVersion()).toVersion(target).scheduledDate(current.getNextRenewalDate())
                .fromBillingCycle(current.getBillingCycle()).toBillingCycle(targetCycle)
                .chargeAmount(priceForCycle(target, targetCycle)).status("PENDING").reason(normalizeReason(reason)).build());
        auditService.logTransition(current.getOwnerSubscriptionId(), ownerId, "DOWNGRADE_SCHEDULED",
                current.getVersion().getVersionId(), target.getVersionId(),
                priceForCycle(current.getVersion(), current.getBillingCycle()), priceForCycle(target, targetCycle),
                null, normalizeReason(reason), "OWNER");
        return PendDowngradeResult.builder().pendingTransitionId(pending.getTransitionId())
                .fromVersionId(current.getVersion().getVersionId()).toVersionId(target.getVersionId())
                .scheduledDate(pending.getScheduledDate()).createdAt(LocalDateTime.now()).build();
    }

    /** Schedules a billing-cycle change for renewal without charging the owner immediately. */
    public BillingCycleChangeResult beginBillingCycleChange(UUID ownerId, String requestedCycle, String pendingResolution) {
        OwnerSubscription current = getActiveSubscriptionForUpdate(ownerId);
        List<SubscriptionPendingTransition> open = pendingTransitionRepository.findOpenByOwnerSubscriptionIdForUpdate(current.getOwnerSubscriptionId());
        assertNoConfirmedFutureTransition(current, open);
        String targetCycle = BillingCyclePricing.normalize(requestedCycle);
        String currentCycle = BillingCyclePricing.normalize(current.getBillingCycle());
        SubscriptionPendingTransition awaitingPayment = open.stream()
                .filter(t -> "PENDING_PAYMENT".equals(t.getStatus())).findFirst().orElse(null);
        if (awaitingPayment != null) {
            if ("BILLING_CYCLE_CHANGE".equals(awaitingPayment.getTransitionType())
                    && targetCycle.equals(awaitingPayment.getToBillingCycle())) {
                return BillingCycleChangeResult.builder().pendingTransitionId(awaitingPayment.getTransitionId())
                        .subscriptionId(current.getOwnerSubscriptionId()).fromBillingCycle(awaitingPayment.getFromBillingCycle())
                        .toBillingCycle(awaitingPayment.getToBillingCycle()).scheduledDate(awaitingPayment.getScheduledDate())
                        .toVersionId(awaitingPayment.getToVersion().getVersionId()).chargeAmount(awaitingPayment.getChargeAmount())
                        .paymentRequired(true).build();
            }
            assertNoPendingPayment(open, "billing-cycle change");
        }
        if (targetCycle.equals(currentCycle)) throw new ValidationException("This billing cycle is already active");
        LocalDate scheduledDate = current.getNextRenewalDate();
        if (scheduledDate == null || !scheduledDate.isAfter(LocalDate.now())) {
            throw new ValidationException("The current subscription has no valid renewal date for a billing-cycle change");
        }
        SubscriptionPendingTransition scheduled = open.stream().filter(t -> "PENDING".equals(t.getStatus())).findFirst().orElse(null);
        SubscriptionPlanVersion targetVersion = resolveBillingCycleVersion(current, scheduled, pendingResolution);
        BigDecimal targetPrice = priceForCycle(targetVersion, targetCycle);
        if (scheduled != null) supersede(scheduled, ownerId, "Superseded by a new billing-cycle change request");
        SubscriptionPendingTransition transition = pendingTransitionRepository.save(SubscriptionPendingTransition.builder()
                .ownerSubscription(current).owner(current.getOwner()).transitionType("BILLING_CYCLE_CHANGE")
                .fromVersion(current.getVersion()).toVersion(targetVersion).fromBillingCycle(currentCycle)
                .toBillingCycle(targetCycle).scheduledDate(scheduledDate).status("PENDING")
                .chargeAmount(targetPrice).reason("Requested by owner").build());
        auditService.logTransition(current.getOwnerSubscriptionId(), ownerId, "BILLING_CYCLE_CHANGE_SCHEDULED",
                current.getVersion().getVersionId(), targetVersion.getVersionId(),
                priceForCycle(current.getVersion(), currentCycle), targetPrice, null,
                currentCycle + " to " + targetCycle + " effective " + scheduledDate, "OWNER");
        return BillingCycleChangeResult.builder().pendingTransitionId(transition.getTransitionId())
                .subscriptionId(current.getOwnerSubscriptionId()).fromBillingCycle(currentCycle).toBillingCycle(targetCycle)
                .scheduledDate(scheduledDate).toVersionId(targetVersion.getVersionId()).chargeAmount(targetPrice)
                .paymentRequired(false).build();
    }

    /** Called only after gateway signature validation; period ownership remains unchanged until renewal. */
    public void completePaidBillingCycleChange(UUID ownerId, UUID transitionId, BigDecimal paidAmount, String paymentReference) {
        completePaidFutureTransition(ownerId, transitionId, paidAmount, paymentReference);
    }

    /** Locks a scheduled downgrade or billing-cycle change while its checkout is in progress. */
    public ConfirmPendingTransitionResult beginFutureTransitionConfirmation(UUID ownerId, UUID transitionId) {
        SubscriptionPendingTransition transition = pendingTransitionRepository.findByIdForUpdate(transitionId)
                .orElseThrow(() -> new NotFoundException("Pending transition not found"));
        if (!transition.getOwner().getUserId().equals(ownerId)) throw new ValidationException("This pending transition does not belong to the current owner");
        if (!("DOWNGRADE".equals(transition.getTransitionType()) || "BILLING_CYCLE_CHANGE".equals(transition.getTransitionType()))) {
            throw new ValidationException("Only a downgrade or billing-cycle change can be confirmed for a future renewal");
        }
        if (Boolean.TRUE.equals(transition.getIsConfirmed())) {
            throw new ValidationException("This future transition has already been paid and locked");
        }
        if (!"PENDING".equals(transition.getStatus()) && !"PENDING_PAYMENT".equals(transition.getStatus())) {
            throw new ValidationException("Only a pending subscription change can be confirmed");
        }
        OwnerSubscription subscription = transition.getOwnerSubscription();
        if (!Boolean.TRUE.equals(subscription.getIsActive()) || subscription.getStatus() != SubscriptionStatus.ACTIVE) {
            throw new ValidationException("The current subscription is no longer eligible for a future transition");
        }
        transition.setStatus("PENDING_PAYMENT");
        pendingTransitionRepository.save(transition);
        return ConfirmPendingTransitionResult.builder().transitionId(transition.getTransitionId())
                .subscriptionId(subscription.getOwnerSubscriptionId()).toVersionId(transition.getToVersion().getVersionId())
                .billingCycle(transition.getToBillingCycle()).chargeAmount(transition.getChargeAmount()).build();
    }

    /** Called only after gateway signature verification; the transition remains scheduled until renewal. */
    public OwnerSubscription completePaidFutureTransition(UUID ownerId, UUID transitionId, BigDecimal paidAmount, String paymentReference) {
        SubscriptionPendingTransition transition = pendingTransitionRepository.findByIdForUpdate(transitionId)
                .orElseThrow(() -> new NotFoundException("Future transition not found"));
        if (!transition.getOwner().getUserId().equals(ownerId)
                || !("DOWNGRADE".equals(transition.getTransitionType()) || "BILLING_CYCLE_CHANGE".equals(transition.getTransitionType()))
                || !"PENDING_PAYMENT".equals(transition.getStatus())) {
            throw new ValidationException("This future transition is no longer awaiting payment");
        }
        OwnerSubscription subscription = transition.getOwnerSubscription();
        transition.setStatus("PENDING");
        transition.setIsConfirmed(true);
        subscription.setIsFutureTransitionExist(true);
        pendingTransitionRepository.save(transition);
        subscriptionRepository.save(subscription);
        auditService.logTransition(subscription.getOwnerSubscriptionId(), ownerId,
                "BILLING_CYCLE_CHANGE".equals(transition.getTransitionType()) ? "BILLING_CYCLE_CHANGE_CONFIRMED" : "DOWNGRADE_CONFIRMED",
                transition.getFromVersion().getVersionId(), transition.getToVersion().getVersionId(),
                priceForTransitionVersion(transition, false), priceForTransitionVersion(transition, true), paidAmount,
                "Prepaid; effective " + transition.getScheduledDate() + " (payment: " + paymentReference + ")", "PAYMENT_GATEWAY");
        return subscription;
    }

    @Transactional(readOnly = true)
    public SubscriptionTransitionDto.TransitionPreviewResponse previewScheduledChange(UUID ownerId,
            SubscriptionTransitionDto.TransitionPreviewRequest request) {
        OwnerSubscription current = getActiveSubscription(ownerId);
        List<SubscriptionPendingTransition> open = pendingTransitionRepository.findOpenByOwnerSubscriptionId(current.getOwnerSubscriptionId());
        if (open.stream().anyMatch(t -> "PENDING_PAYMENT".equals(t.getStatus()))) {
            return SubscriptionTransitionDto.TransitionPreviewResponse.builder().blockedByPendingPayment(true)
                    .message("A payment is already awaiting completion. Finish, fail, or cancel it before making another subscription change.").build();
        }
        SubscriptionPendingTransition pending = open.stream().filter(t -> "PENDING".equals(t.getStatus())).findFirst().orElse(null);
        if (pending == null) return SubscriptionTransitionDto.TransitionPreviewResponse.builder().build();
        if ("DOWNGRADE".equalsIgnoreCase(request.getRequestedType())) {
            SubscriptionPlanVersion requested = getPurchasableVersion(request.getTargetVersionId());
            return previewForDowngrade(current, pending, requested);
        }
        if ("BILLING_CYCLE_CHANGE".equalsIgnoreCase(request.getRequestedType())) {
            String requestedCycle = BillingCyclePricing.normalize(request.getTargetBillingCycle());
            return previewForCycleChange(current, pending, requestedCycle);
        }
        throw new ValidationException("Preview type must be DOWNGRADE or BILLING_CYCLE_CHANGE");
    }

    public void cancelPendingDowngrade(UUID ownerId, UUID transitionId, String reason) {
        SubscriptionPendingTransition transition = pendingTransitionRepository.findById(transitionId)
                .orElseThrow(() -> new NotFoundException("Pending transition not found"));
        if (!transition.getOwner().getUserId().equals(ownerId)) throw new ValidationException("This pending transition does not belong to the current owner");
        if (!("PENDING".equals(transition.getStatus()) || "PENDING_PAYMENT".equals(transition.getStatus()))) {
            throw new ValidationException("Only a pending subscription change can be cancelled");
        }
        if (Boolean.TRUE.equals(transition.getIsConfirmed())) {
            throw new ValidationException("A prepaid future transition is locked and cannot be cancelled");
        }
        if ("PENDING_PAYMENT".equals(transition.getStatus())) {
            paymentRepository.findByTransitionIdAndStatus(transitionId, PaymentStatus.PENDING).ifPresent(payment -> {
                payment.setStatus(PaymentStatus.CANCELLED);
                payment.setFailureReason("Checkout cancelled by owner");
                paymentRepository.save(payment);
            });
        }
//        if ("BILLING_CYCLE_CHANGE".equals(transition.getTransitionType())) {
//            paymentRepository.findByTransitionIdAndStatus(transitionId, PaymentStatus.COMPLETED)
//                    .ifPresent(payment -> paymentService.refundSubscriptionTransitionPayment(payment,
//                            "Billing-cycle change cancelled before " + transition.getScheduledDate()));
//        }
        transition.setStatus("CANCELLED");
        transition.setReason(normalizeReason(reason));
        pendingTransitionRepository.save(transition);
        auditService.logTransition(transition.getOwnerSubscription().getOwnerSubscriptionId(), ownerId,
                "BILLING_CYCLE_CHANGE".equals(transition.getTransitionType()) ? "BILLING_CYCLE_CHANGE_CANCELLED"
                        : "UPGRADE".equals(transition.getTransitionType()) ? "UPGRADE_CANCELLED" : "DOWNGRADE_CANCELLED",
                transition.getFromVersion().getVersionId(), transition.getToVersion().getVersionId(),
                priceForTransitionVersion(transition, false), priceForTransitionVersion(transition, true), null,
                transition.getReason(), "OWNER");
    }

    /** A failed or abandoned checkout releases the subscription for a new request. */
    public void cancelPendingPayment(UUID transitionId, String reason) {
        SubscriptionPendingTransition transition = pendingTransitionRepository.findById(transitionId)
                .orElseThrow(() -> new NotFoundException("Pending payment transition not found"));
        if (!"PENDING_PAYMENT".equals(transition.getStatus())) return;
        transition.setStatus("CANCELLED");
        transition.setReason(normalizeReason(reason));
        pendingTransitionRepository.save(transition);
        auditService.logTransition(transition.getOwnerSubscription().getOwnerSubscriptionId(), transition.getOwner().getUserId(),
                "TRANSITION_PAYMENT_CANCELLED", transition.getFromVersion().getVersionId(), transition.getToVersion().getVersionId(),
                priceForTransitionVersion(transition, false), priceForTransitionVersion(transition, true), null,
                transition.getReason(), "PAYMENT_GATEWAY");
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
//                .filter(subscription -> subscription.getStatus() == SubscriptionStatus.ACTIVE)
                .orElseThrow(() -> new NotFoundException("An active subscription is required to change plans"));
    }

    private OwnerSubscription getCurrentActiveSubscriptionForUpdate(UUID ownerId) {
        return subscriptionRepository.findByOwner_UserIdAndIsActiveTrue(ownerId)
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

    private void assertNoPendingPayment(List<SubscriptionPendingTransition> open, String requestedAction) {
        if (open.stream().anyMatch(t -> "PENDING_PAYMENT".equals(t.getStatus()))) {
            throw new ValidationException("A subscription payment is awaiting completion. Finish, fail, or cancel it before requesting " + requestedAction + ".");
        }
    }

    private void assertNoConfirmedFutureTransition(OwnerSubscription subscription, List<SubscriptionPendingTransition> open) {
        if (Boolean.TRUE.equals(subscription.getIsFutureTransitionExist())
                || open.stream().anyMatch(t -> Boolean.TRUE.equals(t.getIsConfirmed()))) {
            throw new ValidationException("A prepaid future subscription transition is already locked until the next renewal");
        }
    }

    private void assertNoDifferentPendingPayment(List<SubscriptionPendingTransition> open, String requestedAction) {
        if (open.stream().anyMatch(t -> "PENDING_PAYMENT".equals(t.getStatus()) && !"UPGRADE".equals(t.getTransitionType()))) {
            throw new ValidationException("A subscription payment is awaiting completion. Finish, fail, or cancel it before requesting " + requestedAction + ".");
        }
    }

    private void supersedeScheduledTransitions(List<SubscriptionPendingTransition> open, UUID ownerId, String reason) {
        open.stream().filter(t -> "PENDING".equals(t.getStatus())).forEach(t -> supersede(t, ownerId, reason));
    }

    private void supersede(SubscriptionPendingTransition transition, UUID ownerId, String reason) {
        transition.setStatus("SUPERSEDED");
        transition.setReason(reason);
        pendingTransitionRepository.save(transition);
        pendingTransitionRepository.flush();
        auditService.logTransition(transition.getOwnerSubscription().getOwnerSubscriptionId(), ownerId, "TRANSITION_SUPERSEDED",
                transition.getFromVersion().getVersionId(), transition.getToVersion().getVersionId(),
                priceForTransitionVersion(transition, false), priceForTransitionVersion(transition, true), null, reason, "OWNER");
    }

    private BigDecimal priceForTransitionVersion(SubscriptionPendingTransition transition, boolean target) {
        String billingCycle = target ? transition.getToBillingCycle() : transition.getFromBillingCycle();
        if (billingCycle == null || billingCycle.isBlank()) {
            billingCycle = transition.getOwnerSubscription().getBillingCycle();
        }
        return priceForCycle(target ? transition.getToVersion() : transition.getFromVersion(), billingCycle);
    }

    private String resolveDowngradeCycle(OwnerSubscription current, SubscriptionPendingTransition scheduled, String resolution) {
        if (scheduled == null) return current.getBillingCycle();
        if ("BILLING_CYCLE_CHANGE".equals(scheduled.getTransitionType()) && "COMBINE".equalsIgnoreCase(resolution)) return scheduled.getToBillingCycle();
        if ("BILLING_CYCLE_CHANGE".equals(scheduled.getTransitionType()) && !"REPLACE".equalsIgnoreCase(resolution)) {
            throw new ValidationException("Choose REPLACE or COMBINE for the existing billing-cycle change");
        }
        if ("DOWNGRADE".equals(scheduled.getTransitionType()) && !"REPLACE".equalsIgnoreCase(resolution)) {
            throw new ValidationException("Choose REPLACE to change the scheduled downgrade");
        }
        return current.getBillingCycle();
    }
    
    private SubscriptionPlanVersion resolveBillingCycleVersion(OwnerSubscription current, SubscriptionPendingTransition scheduled, String resolution) {
        if (scheduled == null) return current.getVersion();
        if ("DOWNGRADE".equals(scheduled.getTransitionType()) && "COMBINE".equalsIgnoreCase(resolution)) return scheduled.getToVersion();
        if ("DOWNGRADE".equals(scheduled.getTransitionType()) && !"REPLACE".equalsIgnoreCase(resolution)) {
            throw new ValidationException("Choose REPLACE or COMBINE for the existing downgrade");
        }
        if ("BILLING_CYCLE_CHANGE".equals(scheduled.getTransitionType()) && !"REPLACE".equalsIgnoreCase(resolution)) {
            throw new ValidationException("Choose REPLACE to change the scheduled billing cycle");
        }
        return current.getVersion();
    }
    
    public void ensureNoFuturePendingTransitions(UUID ownerId){
        List<SubscriptionPendingTransition> pendingTransitions = pendingTransitionRepository.findByOwnerIdAndStatus(ownerId);
        
        if(!pendingTransitions.isEmpty()){
            throw new ValidationException("Not allowed to enable Auto-renew Because future transitions exist , To enable Auto-renew you have to cancel pending transitions");
        }
    }

    private SubscriptionTransitionDto.TransitionPreviewResponse previewForDowngrade(OwnerSubscription current,
            SubscriptionPendingTransition pending, SubscriptionPlanVersion requested) {
        String currentCycle = current.getBillingCycle();
        var replace = choice("REPLACE", requested, currentCycle, current.getNextRenewalDate(), "Schedule the downgrade using the current billing cycle.");
        if (!"BILLING_CYCLE_CHANGE".equals(pending.getTransitionType())) {
            return SubscriptionTransitionDto.TransitionPreviewResponse.builder().decisionRequired(true)
                    .message("The existing scheduled downgrade will be replaced.").replace(replace).build();
        }
        if (!BillingCyclePricing.isAvailable(requested, pending.getToBillingCycle())) {
            return SubscriptionTransitionDto.TransitionPreviewResponse.builder().decisionRequired(true)
                    .message("The selected plan is unavailable with the pending billing cycle.").replace(replace).build();
        }
        return SubscriptionTransitionDto.TransitionPreviewResponse.builder().decisionRequired(true)
                .message("Choose whether to keep the current billing cycle or combine it with this downgrade.")
                .replace(replace).combine(choice("COMBINE", requested, pending.getToBillingCycle(), current.getNextRenewalDate(), "Combine the downgrade with the selected billing cycle.")).build();
    }

    private SubscriptionTransitionDto.TransitionPreviewResponse previewForCycleChange(OwnerSubscription current,
            SubscriptionPendingTransition pending, String requestedCycle) {
        var replace = choice("REPLACE", current.getVersion(), requestedCycle, current.getNextRenewalDate(), "Schedule the requested billing cycle only.");
        if (!"DOWNGRADE".equals(pending.getTransitionType())) {
            return SubscriptionTransitionDto.TransitionPreviewResponse.builder().decisionRequired(true)
                    .message("The existing scheduled billing-cycle change will be replaced.").replace(replace).build();
        }
        if (!BillingCyclePricing.isAvailable(pending.getToVersion(), requestedCycle)) {
            return SubscriptionTransitionDto.TransitionPreviewResponse.builder().decisionRequired(true)
                    .message("The scheduled downgrade plan is unavailable with the selected billing cycle.").replace(replace).build();
        }
        return SubscriptionTransitionDto.TransitionPreviewResponse.builder().decisionRequired(true)
                .message("Choose whether to keep only the billing-cycle change or combine it with the scheduled downgrade.")
                .replace(replace).combine(choice("COMBINE", pending.getToVersion(), requestedCycle, current.getNextRenewalDate(), "Combine the downgrade with the selected billing cycle.")).build();
    }

    private SubscriptionTransitionDto.TransitionChoiceDto choice(String resolution, SubscriptionPlanVersion version,
            String cycle, LocalDate date, String description) {
        return SubscriptionTransitionDto.TransitionChoiceDto.builder().resolution(resolution).versionId(version.getVersionId())
                .planName(version.getPlan().getPlanName()).billingCycle(cycle).effectiveDate(date)
                .price(priceForCycle(version, cycle)).description(description).build();
    }

    private record ProrationQuote(LocalDate periodStart, long periodDays, long remainingDays,
                                  BigDecimal currentPlanCredit, BigDecimal newPlanCharge, BigDecimal amountDueNow) { }

    public record ChangeOptionsResult(List<SubscriptionTransitionDto.TransitionOptionDto> options,
                                      boolean actionAvailable, String message) { }

    @Data @Builder public static class UpgradeResult {
        private UUID pendingTransitionId; private UUID subscriptionId; private UUID fromVersionId; private UUID toVersionId; private BigDecimal chargeAmount;
    }
    @Data @Builder public static class PendDowngradeResult {
        private UUID pendingTransitionId; private UUID fromVersionId; private UUID toVersionId; private LocalDate scheduledDate; private LocalDateTime createdAt;
    }
    @Data @Builder public static class BillingCycleChangeResult {
        private UUID pendingTransitionId; private UUID subscriptionId; private String fromBillingCycle; private String toBillingCycle;
        private LocalDate scheduledDate; private UUID toVersionId; private BigDecimal chargeAmount; private boolean paymentRequired;
    }
    @Data @Builder public static class ConfirmPendingTransitionResult {
        private UUID transitionId; private UUID subscriptionId; private UUID toVersionId; private String billingCycle; private BigDecimal chargeAmount;
    }
}
