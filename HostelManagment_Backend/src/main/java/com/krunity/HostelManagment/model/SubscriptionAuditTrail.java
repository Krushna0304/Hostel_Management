package com.krunity.HostelManagment.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Subscription Audit Trail
 * Complete history of all subscription transitions, customizations, and state changes
 * Used for compliance, debugging, and user support
 */
@Entity
@Table(
    name = "subscription_audit_trail",
    indexes = {
        @Index(
            name = "idx_audit_trail_owner_subscription",
            columnList = "owner_subscription_id"
        ),
        @Index(
            name = "idx_audit_trail_owner",
            columnList = "owner_id"
        ),
        @Index(
            name = "idx_audit_trail_type",
            columnList = "transition_type"
        ),
        @Index(
            name = "idx_audit_trail_timestamp",
            columnList = "created_at"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionAuditTrail {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(
        name = "audit_id",
        updatable = false,
        nullable = false
    )
    private UUID auditId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_subscription_id", nullable = false)
    private OwnerSubscription ownerSubscription;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    /**
     * Type of transition:
     * CREATED - Initial subscription created
     * UPGRADED - Owner upgraded to higher tier
     * DOWNGRADED - Owner downgraded (scheduled or applied)
     * CANCELLED - Subscription cancelled
     * CUSTOMIZED - Feature limit customized
     * DEACTIVATED - Subscription deactivated (usually by admin)
     */
    @Column(name = "transition_type", length = 50, nullable = false)
    private String transitionType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "from_version_id")
    private SubscriptionPlanVersion fromVersion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "to_version_id", nullable = false)
    private SubscriptionPlanVersion toVersion;

    /**
     * Price of the plan before transition
     */
    @Column(name = "from_price")
    private BigDecimal fromPrice;

    /**
     * Price of the plan after transition
     */
    @Column(name = "to_price", nullable = false)
    private BigDecimal toPrice;

    /**
     * Pro-ration amount (for upgrades)
     * Positive = charge difference
     * Null = not applicable for this transition
     */
    @Column(name = "prorated_amount")
    private BigDecimal proratedAmount;

    /**
     * Reason for transition or additional context
     */
    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    /**
     * Actor who initiated transition:
     * ADMIN - Administrator assigned or modified
     * OWNER - Owner initiated (upgrade/downgrade)
     * SYSTEM - Automated process (downgrade at cycle boundary, renewal)
     * PAYMENT_GATEWAY - Payment processor triggered
     */
    @Column(name = "actor", length = 50, nullable = false)
    private String actor;

    @CreationTimestamp
    @Column(
        name = "created_at",
        updatable = false,
        nullable = false
    )
    private LocalDateTime createdAt;
}
