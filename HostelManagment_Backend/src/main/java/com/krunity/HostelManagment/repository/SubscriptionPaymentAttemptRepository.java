package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.SubscriptionPaymentAttempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SubscriptionPaymentAttemptRepository extends JpaRepository<SubscriptionPaymentAttempt, UUID> {

    Optional<SubscriptionPaymentAttempt> findFirstBySubscriptionPayment_PaymentIdAndProviderPaymentId(
            UUID subscriptionPaymentId,
            String providerPaymentId
    );

    long countBySubscriptionPayment_PaymentIdAndStatus(UUID subscriptionPaymentId, com.krunity.HostelManagment.enums.PaymentStatus status);

    Optional<SubscriptionPaymentAttempt> findFirstBySubscriptionPayment_PaymentIdAndStatusOrderByOccurredAtDesc(
            UUID subscriptionPaymentId,
            com.krunity.HostelManagment.enums.PaymentStatus status
    );
}
