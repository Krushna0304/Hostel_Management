package com.krunity.HostelManagment.model;

import com.krunity.HostelManagment.enums.CashPaymentSubjectType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

/** One business payable covered by a central cash-payment intent. */
@Entity
@Table(name = "cash_payment_allocations", uniqueConstraints =
        @UniqueConstraint(name = "uk_cash_payment_allocation", columnNames = {"intent_id", "subject_type", "subject_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CashPaymentAllocation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "allocation_id", updatable = false, nullable = false)
    private UUID allocationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "intent_id", nullable = false, updatable = false)
    private CashPaymentIntent intent;

    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", nullable = false, length = 40)
    private CashPaymentSubjectType subjectType;

    @Column(name = "subject_id", nullable = false)
    private UUID subjectId;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;
}
