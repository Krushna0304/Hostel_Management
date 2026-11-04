package com.krunity.HostelManagment.model;

import com.krunity.HostelManagment.enums.PaymentStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "subscription_payments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionPayment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "payment_id", updatable = false, nullable = false)
    private UUID paymentId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_subscription_id", nullable = false)
    private OwnerSubscription ownerSubscription;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "version_id", nullable = false)
    private SubscriptionPlanVersion version;

    // Retains the plan identity required by the existing payment-table schema.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plan_id", nullable = false)
    private SubscriptionPlan plan;

    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    @Column(name = "currency", length = 3, nullable = false)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "billing_period_start", nullable = false)
    private LocalDate billingPeriodStart;

    @Column(name = "billing_period_end", nullable = false)
    private LocalDate billingPeriodEnd;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 50, nullable = false)
    @Builder.Default
    /** Status of the provider order. Individual gateway outcomes are in SubscriptionPaymentAttempt. */
    private PaymentStatus status = PaymentStatus.PENDING;

    @Column(name = "payment_method", length = 50)
    private String paymentMethod;  // RAZORPAY, STRIPE, BANK_TRANSFER, MANUAL

    @Column(name = "payment_reference", length = 100)
    private String paymentReference;  // External payment ID (razorpay_payment_id, etc.)

    @Column(name = "provider_order_id", length = 100, nullable = false, unique = true)
    private String providerOrderId;

    @Column(name = "billing_cycle", length = 20, nullable = false)
    private String billingCycle;

    /** Identifies whether this order is a new subscription/recovery payment or an upgrade charge. */
    @Column(name = "payment_purpose", length = 30, nullable = false)
    @Builder.Default
    private String paymentPurpose = "SUBSCRIPTION";

    /** Links an upgrade order to its pending transition until payment is verified. */
    @Column(name = "transition_id")
    private UUID transitionId;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "failed_at")
    private LocalDateTime failedAt;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @OneToOne(mappedBy = "payment")
    private SubscriptionInvoice invoice;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;
}
