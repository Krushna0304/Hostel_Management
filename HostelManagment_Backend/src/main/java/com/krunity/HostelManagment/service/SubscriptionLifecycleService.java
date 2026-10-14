package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.enums.SubscriptionStatus;
import com.krunity.HostelManagment.model.OwnerSubscription;
import com.krunity.HostelManagment.repository.OwnerSubscriptionRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** Keeps persisted subscription status aligned with its trial and billing dates. */
@Service
@Slf4j
public class SubscriptionLifecycleService {

    private final OwnerSubscriptionRepository subscriptionRepository;

    public SubscriptionLifecycleService(OwnerSubscriptionRepository subscriptionRepository) {
        this.subscriptionRepository = subscriptionRepository;
    }

    @Scheduled(cron = "0 5 0 * * *")
    @Transactional
    public void updateSubscriptionStatuses() {
        LocalDateTime now = LocalDateTime.now();
        for (OwnerSubscription subscription : subscriptionRepository.findByIsActiveTrue()) {
            SubscriptionStatus current = subscription.getStatus();
            SubscriptionStatus next = resolveStatus(subscription, now);
            if (next != current) {
                subscription.setStatus(next);
                subscriptionRepository.save(subscription);
                log.info("Subscription status updated - subscriptionId: {}, from: {}, to: {}",
                        subscription.getOwnerSubscriptionId(), current, next);
            }
        }
    }

    private SubscriptionStatus resolveStatus(OwnerSubscription subscription, LocalDateTime now) {
        if (subscription.getStatus() == SubscriptionStatus.PENDING_PAYMENT
                || subscription.getStatus() == SubscriptionStatus.CANCELLED
                || subscription.getStatus() == SubscriptionStatus.SUSPENDED
                || subscription.getStatus() == SubscriptionStatus.EXPIRED) {
            return subscription.getStatus();
        }

        if (subscription.getStatus() == SubscriptionStatus.TRIAL) {
            return subscription.getTrialEndsAt() != null && !now.isBefore(subscription.getTrialEndsAt())
                    ? SubscriptionStatus.EXPIRED
                    : SubscriptionStatus.TRIAL;
        }

        // A null end date is the permanent free-plan convention.
        if (subscription.getEndDate() == null) {
            return SubscriptionStatus.ACTIVE;
        }

        if (subscription.getStatus() == SubscriptionStatus.GRACE_PERIOD) {
            return subscription.getGracePeriodEndsAt() != null && !now.isBefore(subscription.getGracePeriodEndsAt())
                    ? SubscriptionStatus.EXPIRED
                    : SubscriptionStatus.GRACE_PERIOD;
        }

        if (!now.isBefore(subscription.getEndDate())) {
            int graceDays = subscription.getVersion() != null && subscription.getVersion().getGracePeriodDays() != null
                    ? subscription.getVersion().getGracePeriodDays()
                    : 0;
            if (graceDays <= 0) {
                return SubscriptionStatus.EXPIRED;
            }
            subscription.setGracePeriodEndsAt(subscription.getEndDate().plusDays(graceDays));
            return SubscriptionStatus.GRACE_PERIOD;
        }

        return subscription.getEndDate().minusDays(30).isAfter(now)
                ? SubscriptionStatus.ACTIVE
                : SubscriptionStatus.EXPIRING;
    }
}
