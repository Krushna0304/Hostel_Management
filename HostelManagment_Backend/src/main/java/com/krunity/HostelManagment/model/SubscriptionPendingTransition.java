package com.krunity.HostelManagment.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Subscription Pending Transition
 * Tracks scheduled subscription changes (downgrades, pending upgrades)
 * Used for managing future billing cycle transitions
 */
@Entity
@Table(
    name = "subscription_pending_transitions",
    indexes = {
        @Index(
            name = "idx_pending_transitions_subscription",
            columnList = "owner_subscription_id"
        ),
        @Index(
            name = "idx_pending_transitions_owner",
            columnList = "owner_id"
        ),
        @Index(
            name = "idx_pending_transitions_scheduled_date",
            columnList = "scheduled_date"
        ),
        @Index(
            name = "idx_pending_transitions_status",
            columnList = "status"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionPendingTransition {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(
        name = "transition_id",
        updatable = false,
        nullable = false
    )
    private UUID transitionId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_subscription_id", nullable = false)
    private OwnerSubscription ownerSubscription;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    /**
     * Type of pending transition:
     * DOWNGRADE - Scheduled downgrade for next billing cycle
     * UPGRADE_PENDING - Pending upgrade (rarely used, most upgrades are immediate)
     */
    @Column(name = "transition_type", length = 50, nullable = false)
    private String transitionType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "from_version_id", nullable = false)
    private SubscriptionPlanVersion fromVersion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "to_version_id", nullable = false)
    private SubscriptionPlanVersion toVersion;

    /**
     * Date when this transition should be applied
     * Typically: owner subscription's next renewal date
     */
    @Column(name = "scheduled_date", nullable = false)
    private LocalDate scheduledDate;

    /**
     * Status of transition:
     * PENDING - Awaiting scheduled date
     * APPLIED - Transition has been applied
     * CANCELLED - Owner cancelled the pending transition
     */
    @Column(name = "status", length = 50, nullable = false)
    @Builder.Default
    private String status = "PENDING";

    /** True only after the owner has successfully prepaid this scheduled transition. */
    @Column(name = "is_confirmed", nullable = false, columnDefinition = "boolean default false")
    @Builder.Default
    private Boolean isConfirmed = false;

    /**
     * Reason for the transition
     */
    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    /** Populated for a billing-frequency transition; null for a plan-only transition. */
    @Column(name = "from_billing_cycle", length = 20)
    private String fromBillingCycle;

    @Column(name = "to_billing_cycle", length = 20)
    private String toBillingCycle;

    /** Payment amount for a scheduled billing-cycle purchase; retained for decision cards and audit. */
    @Column(name = "charge_amount", precision = 19, scale = 2)
    private java.math.BigDecimal chargeAmount;

    /**
     * Timestamp when transition was applied (null if not yet applied)
     */
    @Column(name = "applied_at")
    private LocalDateTime appliedAt;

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
