package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.AdminSubscriptionPlanDto;
import com.krunity.HostelManagment.dto.SubscriptionResponse;
import com.krunity.HostelManagment.dto.OwnerRegistrationRequest;
import com.krunity.HostelManagment.dto.OwnerRegistrationResponse;
import com.krunity.HostelManagment.enums.SubscriptionAccessDecision;
import com.krunity.HostelManagment.enums.SubscriptionAccessResult;
import com.krunity.HostelManagment.enums.SubscriptionStatus;
import com.krunity.HostelManagment.enums.SubscriptionTier;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.exception.AlreadyExistException;
import com.krunity.HostelManagment.exception.ValidationException;
import com.krunity.HostelManagment.model.OwnerSubscription;
import com.krunity.HostelManagment.model.SubscriptionPlan;
import com.krunity.HostelManagment.model.SubscriptionPlanVersion;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.model.Role;
import com.krunity.HostelManagment.repository.AdminSubscriptionPlanRepository;
import com.krunity.HostelManagment.repository.OwnerSubscriptionRepository;
import com.krunity.HostelManagment.repository.SubscriptionPlanVersionRepository;
import com.krunity.HostelManagment.repository.UserRepository;
import com.krunity.HostelManagment.repository.RoleRepository;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@AllArgsConstructor
public class SubscriptionService {

    private OwnerSubscriptionRepository subscriptionRepository;
    private AdminSubscriptionAssignmentService adminSubscriptionAssignmentService;
    private SubscriptionPlanVersionRepository subscriptionPlanVersionRepository;
    private UserRepository userRepository;
    private AdminSubscriptionPlanRepository adminSubscriptionPlanRepository;
    private AdminSubscriptionPlanService adminSubscriptionPlanService;
    private PasswordEncoder passwordEncoder;
    private RoleRepository roleRepository;
    private CashPaymentOtpService cashPaymentOtpService;
    private SubscriptionAuditTrailService auditService;
    private OwnerSubscriptionEntitlementService entitlementService;

    @Transactional(readOnly = true) 
    public List<AdminSubscriptionPlanDto.PlanDetail> getActivePlans() {
        List<SubscriptionPlan> activePlans = adminSubscriptionPlanRepository.findByIsActive(true);
        return activePlans.stream()
                .map(plan -> adminSubscriptionPlanService.getPlanDetail(plan.getPlanId()))
                .filter(plan -> plan.getCurrentVersionId() != null) // Only include plans with current version
                .sorted(Comparator.comparing(
                        (AdminSubscriptionPlanDto.PlanDetail plan) -> 
                                plan.getPriceMonthly() != null ? plan.getPriceMonthly().doubleValue() : Double.MAX_VALUE
                ))
                .collect(Collectors.toList());
    }

    public OwnerSubscription getActiveSubscription(UUID ownerId) {
        return subscriptionRepository.findByOwner_UserIdAndIsActiveTrue(ownerId)
                .orElse(createDefaultFreeSubscription(ownerId));
    }

    @Transactional
    public OwnerSubscription createDefaultFreeSubscription(UUID ownerId) {
        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new NotFoundException("Owner not found"));

        OwnerSubscription subscription = OwnerSubscription.builder()
                .owner(owner)
                .startDate(LocalDateTime.now())
                .isActive(true)
                .build();

        return subscriptionRepository.save(subscription);
    }

    @Transactional
    public OwnerSubscription createSubscriptionForTier(User owner, SubscriptionTier tier) {
        OwnerSubscription.OwnerSubscriptionBuilder builder = OwnerSubscription.builder()
                .owner(owner)
                .startDate(LocalDateTime.now())
                .isActive(true);
       
          
        return subscriptionRepository.save(builder.build());
    }

   /**
     * Upgrade subscription tier
     */
    // @Transactional
    // public SubscriptionResponse upgradeSubscription(UUID ownerId, SubscriptionTier newTier) {
    //     OwnerSubscription subscription = getActiveSubscription(ownerId);
        
    //     // Deactivate old subscription
    //     subscription.setIsActive(false);
    //     subscriptionRepository.save(subscription);

    //     // Create new subscription with upgraded tier
    //     OwnerSubscription newSubscription = createSubscriptionForTier(subscription.getOwner(), newTier);
    //     return toResponse(newSubscription);
    // }

    // private SubscriptionResponse toResponse(OwnerSubscription subscription) {
    //     return SubscriptionResponse.builder()
    //             .subscriptionId(subscription.getOwnerSubscriptionId())
    //             .startDate(subscription.getStartDate())
    //             .endDate(subscription.getEndDate())
    //             .isActive(subscription.getIsActive())
    //             .build();
    // }



    public SubscriptionAccessDecision checkAccess(UUID ownerId) {

    OwnerSubscription subscription =
            subscriptionRepository.findActiveByOwnerId(ownerId);

    if (subscription == null) {
        return new SubscriptionAccessDecision(
                false,
                SubscriptionAccessResult.NO_SUBSCRIPTION,
                "No active subscription found"
        );
    }

    LocalDateTime now = LocalDateTime.now();

    SubscriptionAccessResult result = switch (subscription.getStatus()) {

        case TRIAL ->
                subscription.getTrialEndsAt() != null && now.isBefore(subscription.getTrialEndsAt())
                        ? SubscriptionAccessResult.ALLOWED
                        : SubscriptionAccessResult.TRIAL_EXPIRED;

        case ACTIVE, EXPIRING ->
                // Free plans do not have an end date and remain active indefinitely.
                subscription.getEndDate() == null || now.isBefore(subscription.getEndDate())
                        ? SubscriptionAccessResult.ALLOWED
                        : SubscriptionAccessResult.EXPIRED;

        case GRACE_PERIOD ->
                subscription.getGracePeriodEndsAt() != null && now.isBefore(subscription.getGracePeriodEndsAt())
                        ? SubscriptionAccessResult.ALLOWED
                        : SubscriptionAccessResult.GRACE_PERIOD_EXPIRED;

        case PENDING_PAYMENT ->
                SubscriptionAccessResult.PAYMENT_REQUIRED;

        case EXPIRED ->
                SubscriptionAccessResult.EXPIRED;

        case CANCELLED ->
                SubscriptionAccessResult.CANCELLED;

        case SUSPENDED ->
                SubscriptionAccessResult.SUSPENDED;
    };

    boolean allowed = result == SubscriptionAccessResult.ALLOWED;

    String message = switch (result) {
        case ALLOWED -> "Subscription is active";
        case PAYMENT_REQUIRED -> "Payment is required";
        case TRIAL_EXPIRED -> "Your trial has expired";
        case EXPIRED -> "Your subscription has expired";
        case GRACE_PERIOD_EXPIRED -> "Your grace period has expired";
        case CANCELLED -> "Your subscription has been cancelled";
        case SUSPENDED -> "Your subscription has been suspended";
        case NO_SUBSCRIPTION -> "No subscription found";
    };

    return new SubscriptionAccessDecision(
            allowed,
            result,
            message
    );
}

    public SubscriptionAccessDecision ensureUpgradeAllowed(UUID  ownerId) {
        OwnerSubscription subscription =
                subscriptionRepository.findActiveByOwnerId(ownerId);

        if (subscription == null) {
            return new SubscriptionAccessDecision(
                    false,
                    SubscriptionAccessResult.NO_SUBSCRIPTION,
                    "No active subscription found"
            );
        }

        LocalDateTime now = LocalDateTime.now();

        SubscriptionAccessResult result = switch (subscription.getStatus()) {

            case ACTIVE, EXPIRING ->
                // Free plans do not have an end date and remain active indefinitely.
                    subscription.getEndDate() == null || now.isBefore(subscription.getEndDate())
                            ? SubscriptionAccessResult.ALLOWED
                            : SubscriptionAccessResult.EXPIRED;

            case GRACE_PERIOD ->
                    subscription.getGracePeriodEndsAt() != null && now.isBefore(subscription.getGracePeriodEndsAt())
                            ? SubscriptionAccessResult.ALLOWED
                            : SubscriptionAccessResult.GRACE_PERIOD_EXPIRED;

            case PENDING_PAYMENT ->
                    SubscriptionAccessResult.PAYMENT_REQUIRED;

            case EXPIRED ->
                    SubscriptionAccessResult.EXPIRED;

            case CANCELLED ->
                    SubscriptionAccessResult.CANCELLED;

            case SUSPENDED ->
                    SubscriptionAccessResult.SUSPENDED;
            case TRIAL ->
                    subscription.getTrialEndsAt() != null && now.isBefore(subscription.getTrialEndsAt())
                            ? SubscriptionAccessResult.NO_SUBSCRIPTION
                            : SubscriptionAccessResult.TRIAL_EXPIRED;

        };

        boolean allowed = result == SubscriptionAccessResult.ALLOWED;

        String message = switch (result) {
            case ALLOWED -> "Subscription is active";
            case PAYMENT_REQUIRED -> "Payment is required";
            case TRIAL_EXPIRED -> "Your trial has expired";
            case EXPIRED -> "Your subscription has expired";
            case GRACE_PERIOD_EXPIRED -> "Your grace period has expired";
            case CANCELLED -> "Your subscription has been cancelled";
            case SUSPENDED -> "Your subscription has been suspended";
            case NO_SUBSCRIPTION -> "No subscription found";
        };

        return new SubscriptionAccessDecision(
                allowed,
                result,
                message
        );
    }

        public void assignDefaultSubscriptionPlan(User owner) {
            SubscriptionPlan defaultPlan = adminSubscriptionPlanRepository.findByIsDefaultPlanTrue()
                    .orElseThrow(() -> new NotFoundException("No default subscription plan configured"));
                    
            SubscriptionPlanVersion subPlanVersion = subscriptionPlanVersionRepository.findByPlanPlanIdAndIsCurrentTrue(defaultPlan.getPlanId())
                    .orElseThrow(() -> new NotFoundException("No default subscription plan Version configured"));
            adminSubscriptionAssignmentService.assignSubscriptionToOwner(owner.getUserId(),subPlanVersion.getVersionId(), null);

    }

    /**
     * Register new owner with subscription
     * Validates uniqueness, creates user, seeds defaults, and creates subscription
     */
    @Transactional
    public OwnerRegistrationResponse registerOwnerWithSubscription(OwnerRegistrationRequest request) {
        log.info("Registering new owner - username: {}, versionId: {}", request.getUsername(), request.getVersionId());

        // Validate username uniqueness
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new AlreadyExistException("Username already exists");
        }

        // Validate phone uniqueness
        if (userRepository.existsByPhoneNumber(request.getPhoneNumber())) {
            throw new AlreadyExistException("Phone number already exists");
        }

        // Validate plan version exists and is active/current
        SubscriptionPlanVersion version = subscriptionPlanVersionRepository.findById(request.getVersionId())
                .orElseThrow(() -> new NotFoundException("Subscription plan version not found"));

        if (!version.getIsCurrent()) {
            throw new IllegalArgumentException("Selected plan version is no longer current");
        }

        if (!version.getPlan().getIsActive()) {
            throw new IllegalArgumentException("Selected plan is not active");
        }
        String billingCycle = BillingCyclePricing.normalize(request.getBillingCycle());
        BillingCyclePricing.priceFor(version, billingCycle);

        // Create user with OWNER role
        Role ownerRole = roleRepository.findByName("OWNER")
                .orElseThrow(() -> new NotFoundException("OWNER role not found"));

        String hashedPassword = passwordEncoder.encode(request.getPassword());

        User owner = User.builder()
                .displayName(request.getDisplayName())
                .username(request.getUsername())
                .passwordHash(hashedPassword)
                .phoneNumber(request.getPhoneNumber())
                .role(ownerRole)
                .isActive(true)
                .build();

        owner = userRepository.save(owner);
        log.info("Owner user created - userId: {}, username: {}", owner.getUserId(), owner.getUsername());

        // Seed defaults for owner
        cashPaymentOtpService.seedDefaultsForOwner(owner.getUserId());
        log.debug("Defaults seeded for owner - userId: {}", owner.getUserId());

        // Create subscription from registration
        OwnerRegistrationResponse response = createSubscriptionFromRegistration(owner, version, billingCycle);
        log.info("Owner registration completed - userId: {}, subscriptionStatus: {}", 
                 owner.getUserId(), response.getSubscriptionStatus());

        return response;
    }

    /**
     * Create subscription from registration based on plan type
     * Returns appropriate response based on FREE/TRIAL/PENDING_PAYMENT status
     */
    public OwnerRegistrationResponse createSubscriptionFromRegistration(User owner, SubscriptionPlanVersion version, String billingCycle) {
        log.info("Creating subscription from registration - ownerId: {}, versionId: {}, billingCycle: {}", 
                 owner.getUserId(), version.getVersionId(), billingCycle);

        billingCycle = BillingCyclePricing.normalize(billingCycle);
        BigDecimal selectedPrice = BillingCyclePricing.priceFor(version, billingCycle);
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();

        OwnerSubscription subscription;
        String subscriptionStatus;
        Boolean paymentRequired;
        String nextStep;
        String orderId = null;
        String razorpayKey = null;

        // Check if plan is free
        if (selectedPrice.compareTo(BigDecimal.ZERO) == 0) {
            // FREE PLAN
            subscription = OwnerSubscription.builder()
                    .owner(owner)
                    .version(version)
                    .status(SubscriptionStatus.ACTIVE)
                    .pricePaid(BigDecimal.ZERO)
                    .billingCycle(billingCycle)
                    .startDate(now)
                    .endDate(null)
                    .autoRenew(false)
                    .isActive(true)
                    .build();

            subscription = subscriptionRepository.save(subscription);
            entitlementService.replaceEntitlements(subscription, version);
            log.info("Free subscription created - subscriptionId: {}, ownerId: {}", 
                     subscription.getOwnerSubscriptionId(), owner.getUserId());

            auditService.logTransition(
                    subscription.getOwnerSubscriptionId(),
                    owner.getUserId(),
                    "CREATED",
                    null,
                    version.getVersionId(),
                    null,
                    BigDecimal.ZERO,
                    null,
                    "Free plan activated during registration",
                    "REGISTRATION"
            );

            subscriptionStatus = SubscriptionStatus.ACTIVE.name();
            paymentRequired = false;
            nextStep = "DASHBOARD";

        }
        else if (version.getTrialDays() > 0) {
            // PAID PLAN WITH TRIAL
            LocalDateTime trialEndsAt = now.plusDays(version.getTrialDays());

            subscription = OwnerSubscription.builder()
                    .owner(owner)
                    .version(version)
                    .status(SubscriptionStatus.TRIAL)
                    .pricePaid(BigDecimal.ZERO)
                    .billingCycle(billingCycle)
                    .startDate(now)
                    .trialStartedAt(now)
                    .trialEndsAt(trialEndsAt)
                    .autoRenew(false)
                    .isActive(true)
                    .build();

            subscription = subscriptionRepository.save(subscription);
            entitlementService.replaceEntitlements(subscription, version);
            log.info("Trial subscription created - subscriptionId: {}, ownerId: {}, trialEndsAt: {}", 
                     subscription.getOwnerSubscriptionId(), owner.getUserId(), trialEndsAt);

            auditService.logTransition(
                    subscription.getOwnerSubscriptionId(),
                    owner.getUserId(),
                    "CREATED",
                    null,
                    version.getVersionId(),
                    null,
                    BigDecimal.ZERO,
                    null,
                    "Trial subscription activated during registration - " + version.getTrialDays() + " days",
                    "REGISTRATION"
            );

            subscriptionStatus = SubscriptionStatus.TRIAL.name();
            paymentRequired = false;
            nextStep = "TRIAL_ACTIVE";

        }
        else {
            // PAID PLAN WITHOUT TRIAL (PENDING_PAYMENT)
            subscription = OwnerSubscription.builder()
                    .owner(owner)
                    .version(version)
                    .status(SubscriptionStatus.PENDING_PAYMENT)
                    .pricePaid(BigDecimal.ZERO)
                    .billingCycle(billingCycle)
                    .startDate(now)
                    .autoRenew(false)
                    .isActive(false)
                    .build();

            subscription = subscriptionRepository.save(subscription);
            log.info("Pending payment subscription created - subscriptionId: {}, ownerId: {}", 
                     subscription.getOwnerSubscriptionId(), owner.getUserId());

            auditService.logTransition(
                    subscription.getOwnerSubscriptionId(),
                    owner.getUserId(),
                    "CREATED",
                    null,
                    version.getVersionId(),
                    null,
                    BigDecimal.ZERO,
                    null,
                    "Paid subscription created - awaiting payment",
                    "REGISTRATION"
            );

            subscriptionStatus = SubscriptionStatus.PENDING_PAYMENT.name();
            paymentRequired = true;
            nextStep = "PAYMENT";
            // orderId and razorpayKey will be null; owner must call create-payment-order after login
        }

        return OwnerRegistrationResponse.builder()
                .userId(owner.getUserId())
                .username(owner.getUsername())
                .subscriptionStatus(subscriptionStatus)
                .paymentRequired(paymentRequired)
                .orderId(orderId)
                .razorpayKey(razorpayKey)
                .nextStep(nextStep)
                .build();
    }

    public void ensureNoFutureConfirmedTransitionExist(UUID ownerId){

        OwnerSubscription ownerSubscription = subscriptionRepository.findActiveByOwnerId(ownerId);
        if(ownerSubscription != null && ownerSubscription.getIsFutureTransitionExist()){
            throw new ValidationException("Prepaid future Subscription Already Exist.Not allow to upgrade /Downgrade /change billing cycle");
        }
    }
}
