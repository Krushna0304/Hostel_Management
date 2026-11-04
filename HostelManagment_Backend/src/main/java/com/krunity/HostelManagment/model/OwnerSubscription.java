package com.krunity.HostelManagment.model;

import com.krunity.HostelManagment.enums.SubscriptionStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
    name = "owner_subscriptions",
    indexes = {
        @Index(
            name = "idx_owner_subscription_owner",
            columnList = "owner_id"
        ),
        @Index(
            name = "idx_owner_subscription_version",
            columnList = "version_id"
        ),
        @Index(
            name = "idx_owner_subscription_status",
            columnList = "status"
        ),
        @Index(
            name = "idx_owner_subscription_owner_status",
            columnList = "owner_id,status"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OwnerSubscription {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(
        name = "owner_subscription_id",
        updatable = false,
        nullable = false
    )
    private UUID ownerSubscriptionId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    /*
     * IMPORTANT:
     * This points to the exact version purchased.
     *
     * Owner A -> Professional v1
     * Owner B -> Professional v2
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "version_id", nullable = false)
    private SubscriptionPlanVersion version;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 50, nullable = false)
    @Builder.Default
    private SubscriptionStatus status =
            SubscriptionStatus.ACTIVE;

    /*
     * Actual price paid by this owner.
     *
     * This may differ from the version's current price
     * because of discounts, coupons, special offers, etc.
     */
    @Column(name = "price_paid", nullable = false)
    private BigDecimal pricePaid;

    @Column(name = "billing_cycle", length = 20, nullable = false)
    private String billingCycle;

    @Column(name = "start_date", nullable = false)
    private LocalDateTime startDate;

    @Column(name = "end_date")
    private LocalDateTime endDate;

    @Column(name = "current_billing_period_start")
    private LocalDate currentBillingPeriodStart;

    @Column(name = "current_billing_period_end")
    private LocalDate currentBillingPeriodEnd;

    @Column(name = "next_renewal_date")
    private LocalDate nextRenewalDate;

    @Column(name = "auto_renew", nullable = false)
    @Builder.Default
    private Boolean autoRenew = false;

    /** Prevents replacement/cancellation of a prepaid change until it is applied at renewal. */
    @Column(name = "is_future_transition_exist", nullable = false, columnDefinition = "boolean default false")
    @Builder.Default
    private Boolean isFutureTransitionExist = false;

    /** Razorpay mandate subscription used for unattended renewals. */
    @Column(name = "provider_subscription_id", length = 100, unique = true)
    private String providerSubscriptionId;

    @Column(name = "provider_subscription_status", length = 50)
    private String providerSubscriptionStatus;

    @Column(name = "cancellation_requested_at")
    private LocalDateTime cancellationRequestedAt;

    @Column(name = "cancellation_reason", columnDefinition = "TEXT")
    private String cancellationReason;

    @Column(name = "trial_started_at")
    private LocalDateTime trialStartedAt;

    @Column(name = "trial_ends_at")
    private LocalDateTime trialEndsAt;

    @Column(name = "grace_period_ends_at")
    private LocalDateTime gracePeriodEndsAt;

    @Column(name = "suspended_at")
    private LocalDateTime suspendedAt;

    @Column(name = "suspended_reason", columnDefinition = "TEXT")
    private String suspendedReason;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @CreationTimestamp
    @Column(
        name = "created_at",
        updatable = false,
        nullable = false
    )
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
