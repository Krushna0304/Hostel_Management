package com.krunity.HostelManagment.model;

import com.krunity.HostelManagment.enums.PaymentStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * An immutable gateway outcome for a subscription payment order. A Razorpay
 * order can have several attempts, so this is deliberately separate from the
 * order-level SubscriptionPayment status.
 */
@Entity
@Table(name = "subscription_payment_attempts", indexes = {
        @Index(name = "idx_subscription_payment_attempt_payment", columnList = "subscription_payment_id, occurred_at"),
        @Index(name = "idx_subscription_payment_attempt_provider_payment", columnList = "provider_payment_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionPaymentAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "attempt_id", updatable = false, nullable = false)
    private UUID attemptId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subscription_payment_id", nullable = false)
    private SubscriptionPayment subscriptionPayment;

    @Column(name = "provider_payment_id", length = 100)
    private String providerPaymentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 50, nullable = false)
    private PaymentStatus status;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    /** CLIENT is an immediate browser report; WEBHOOK is gateway-confirmed. */
    @Column(name = "source", length = 20, nullable = false)
    private String source;

    @Column(name = "provider_confirmed", nullable = false)
    @Builder.Default
    private boolean providerConfirmed = false;

    @Column(name = "occurred_at", nullable = false)
    private LocalDateTime occurredAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;
}
