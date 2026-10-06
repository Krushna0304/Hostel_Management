package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.AdminSubscriptionPlanDto;
import com.krunity.HostelManagment.dto.SubscriptionResponse;
import com.krunity.HostelManagment.enums.SubscriptionTier;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.OwnerSubscription;
import com.krunity.HostelManagment.model.SubscriptionPlan;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.AdminSubscriptionPlanRepository;
import com.krunity.HostelManagment.repository.OwnerSubscriptionRepository;
import com.krunity.HostelManagment.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
public class SubscriptionService {

    @Autowired
    private OwnerSubscriptionRepository subscriptionRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AdminSubscriptionPlanRepository adminSubscriptionPlanRepository;

    @Autowired
    private AdminSubscriptionPlanService adminSubscriptionPlanService;

    /**
     * Get all active subscription plans with current version features
     * Used for displaying available plans on landing page
     */
    public List<AdminSubscriptionPlanDto.PlanDetail> getActivePlans() {
        // Fetch all active plans
        List<SubscriptionPlan> activePlans = adminSubscriptionPlanRepository.filterPlans(null, true);

        // Convert each plan to PlanDetail with current version features
        return activePlans.stream()
                .map(plan -> adminSubscriptionPlanService.getPlanDetail(plan.getPlanId()))
                .sorted(Comparator.comparing(
                        (AdminSubscriptionPlanDto.PlanDetail plan) -> 
                                plan.getPriceMonthly() != null ? plan.getPriceMonthly().doubleValue() : Double.MAX_VALUE
                ))
                .collect(Collectors.toList());
    }

    /**
     * Get active subscription for an owner
     */
    public OwnerSubscription getActiveSubscription(UUID ownerId) {
        return subscriptionRepository.findByOwner_UserIdAndIsActiveTrue(ownerId)
                .orElse(createDefaultFreeSubscription(ownerId));
    }

    /**
     * Get subscription response DTO
     */
    // public SubscriptionResponse getSubscriptionResponse(UUID ownerId) {
    //     OwnerSubscription subscription = getActiveSubscription(ownerId);
    //     return toResponse(subscription);
    // }

    /**
     * Create default FREE subscription for new owners
     */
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

    /**
     * Create subscription based on tier with appropriate features
     */
    @Transactional
    public OwnerSubscription createSubscriptionForTier(User owner, SubscriptionTier tier) {
        OwnerSubscription.OwnerSubscriptionBuilder builder = OwnerSubscription.builder()
                .owner(owner)
                .startDate(LocalDateTime.now())
                .isActive(true);
       
          
        return subscriptionRepository.save(builder.build());
    }

    /**
     * Toggle SMS reminders on/off for an owner (persists directly on the active subscription)
     */
    // @Transactional
    // public SubscriptionResponse toggleSmsReminders(UUID ownerId, boolean enabled) {
    //     OwnerSubscription subscription = getActiveSubscription(ownerId);
    //     subscriptionRepository.save(subscription);
    //     log.info("SMS reminders {} for owner {}", enabled ? "enabled" : "disabled", ownerId);
    //     return toResponse(subscription);
    // }

    /**
     * Check if owner has feature enabled
     */
    // public boolean hasFeature(UUID ownerId, String feature) {
    //     OwnerSubscription subscription = getActiveSubscription(ownerId);
    //     return true;
    //     // switch (feature.toLowerCase()) {
    //     //     case "sms_reminders":
    //     //         return subscription.getSmsRemindersEnabled();
    //     //     case "email_reminders":
    //     //         return subscription.getEmailRemindersEnabled();
    //     //     case "custom_templates":
    //     //         return subscription.getCustomTemplatesEnabled();
    //     //     default:
    //     //         return false;
    //     // }
    // }

    // private SubscriptionResponse toResponse(OwnerSubscription subscription) {
    //     return SubscriptionResponse.builder()
    //             .subscriptionId(subscription.getOwnerSubscriptionId())
    //             .startDate(subscription.getStartDate())
    //             .endDate(subscription.getEndDate())
    //             .isActive(subscription.getIsActive())
    //             .build();
    // }
}
