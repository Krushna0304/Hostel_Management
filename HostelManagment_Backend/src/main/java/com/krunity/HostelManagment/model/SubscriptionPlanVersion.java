package com.krunity.HostelManagment.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
    name = "subscription_plan_versions",
    uniqueConstraints = {
        @UniqueConstraint(
            columnNames = {"plan_id", "version_number"},
            name = "uk_plan_version_number"
        )
    },
    indexes = {
        @Index(
            name = "idx_plan_versions_plan",
            columnList = "plan_id"
        ),
        @Index(
            name = "idx_plan_versions_current",
            columnList = "plan_id,is_current"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionPlanVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "version_id", updatable = false, nullable = false)
    private UUID versionId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plan_id", nullable = false)
    private SubscriptionPlan plan;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Column(name = "price_monthly", nullable = false)
    private BigDecimal priceMonthly;

    @Column(name = "price_annually")
    private BigDecimal priceAnnually;

    @Column(name = "price_quarterly")
    private BigDecimal priceQuarterly;

    /** Immutable Razorpay plans, one for each available price/frequency. */
    @Column(name = "razorpay_monthly_plan_id", length = 100)
    private String razorpayMonthlyPlanId;

    @Column(name = "razorpay_quarterly_plan_id", length = 100)
    private String razorpayQuarterlyPlanId;

    @Column(name = "razorpay_annual_plan_id", length = 100)
    private String razorpayAnnualPlanId;

    @Column(name = "trial_days", nullable = false)
    @Builder.Default
    private Integer trialDays = 0;

    @Column(name = "grace_period_days", nullable = false)
    @Builder.Default
    private Integer gracePeriodDays = 7;

    /*
     * Indicates whether this is the currently offered version
     * for new subscriptions.
     */
    @Column(name = "is_current", nullable = false)
    @Builder.Default
    private Boolean isCurrent = true;

    /*
     * Once a version has been assigned to an owner,
     * it should not be modified.
     */
    @Column(name = "is_locked", nullable = false)
    @Builder.Default
    private Boolean isLocked = false;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;
}
