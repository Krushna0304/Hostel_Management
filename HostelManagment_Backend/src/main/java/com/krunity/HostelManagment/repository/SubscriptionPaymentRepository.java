package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.SubscriptionPayment;
import com.krunity.HostelManagment.repository.projection.RevenueTrendProjection;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import com.krunity.HostelManagment.enums.PaymentStatus;

@Repository
public interface SubscriptionPaymentRepository extends JpaRepository<SubscriptionPayment, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT payment FROM SubscriptionPayment payment WHERE payment.providerOrderId = :orderId")
    Optional<SubscriptionPayment> findByProviderOrderIdForUpdate(@Param("orderId") String orderId);

    Optional<SubscriptionPayment> findByTransitionIdAndStatus(UUID transitionId, PaymentStatus status);

    Optional<SubscriptionPayment> findByPaymentReference(String paymentReference);

    Optional<SubscriptionPayment> findByProviderOrderId(String providerOrderId);

    Page<SubscriptionPayment> findByOwnerSubscription_Owner_UserIdOrderByCreatedAtDesc(UUID ownerId, Pageable pageable);

    List<SubscriptionPayment> findByStatusAndPaidAtAfter(PaymentStatus status, LocalDateTime from);

    long countByStatusAndFailedAtAfter(PaymentStatus status, LocalDateTime from);

    @Query("""
            SELECT COALESCE(SUM(payment.amount), 0)
            FROM SubscriptionPayment payment
            WHERE payment.status = :status
              AND payment.paidAt > :from
            """)
    java.math.BigDecimal sumAmountByStatusAndPaidAtAfter(
            @Param("status") PaymentStatus status,
            @Param("from") LocalDateTime from);

    // ─── Revenue Trend Aggregation Queries ───────────────────────────────────

    /**
     * Daily aggregation — groups by calendar day in Asia/Kolkata timezone.
     * Returns one row per day that has COMPLETED or REFUNDED payments.
     * Zero-filled buckets are injected in the service layer.
     */
    @Query(value = """
            SELECT
                CAST(DATE_TRUNC('day', sp.paid_at AT TIME ZONE 'Asia/Kolkata') AS DATE)   AS period_start,
                COALESCE(SUM(CASE WHEN sp.status = 'COMPLETED' THEN sp.amount ELSE 0 END), 0) AS gross,
                COALESCE(SUM(CASE WHEN sp.status = 'REFUNDED'  THEN sp.amount ELSE 0 END), 0) AS refunds,
                COALESCE(COUNT(CASE WHEN sp.status = 'COMPLETED' THEN 1 END), 0)              AS tx_count
            FROM subscription_payments sp
            WHERE sp.paid_at IS NOT NULL
              AND sp.paid_at >= CAST(:fromDate AS TIMESTAMP)
              AND sp.paid_at <  CAST(:toDate   AS TIMESTAMP) + INTERVAL '1 day'
              AND sp.status IN ('COMPLETED', 'REFUNDED')
            GROUP BY CAST(DATE_TRUNC('day', sp.paid_at AT TIME ZONE 'Asia/Kolkata') AS DATE)
            ORDER BY period_start
            """,
            nativeQuery = true)
    List<RevenueTrendProjection> findRevenueTrendDaily(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);

    /**
     * Weekly aggregation — groups by ISO week start (Monday) in Asia/Kolkata timezone.
     */
    @Query(value = """
            SELECT
                CAST(DATE_TRUNC('week', sp.paid_at AT TIME ZONE 'Asia/Kolkata') AS DATE)      AS period_start,
                COALESCE(SUM(CASE WHEN sp.status = 'COMPLETED' THEN sp.amount ELSE 0 END), 0) AS gross,
                COALESCE(SUM(CASE WHEN sp.status = 'REFUNDED'  THEN sp.amount ELSE 0 END), 0) AS refunds,
                COALESCE(COUNT(CASE WHEN sp.status = 'COMPLETED' THEN 1 END), 0)              AS tx_count
            FROM subscription_payments sp
            WHERE sp.paid_at IS NOT NULL
              AND sp.paid_at >= CAST(:fromDate AS TIMESTAMP)
              AND sp.paid_at <  CAST(:toDate   AS TIMESTAMP) + INTERVAL '1 day'
              AND sp.status IN ('COMPLETED', 'REFUNDED')
            GROUP BY CAST(DATE_TRUNC('week', sp.paid_at AT TIME ZONE 'Asia/Kolkata') AS DATE)
            ORDER BY period_start
            """,
            nativeQuery = true)
    List<RevenueTrendProjection> findRevenueTrendWeekly(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);

    /**
     * Monthly aggregation — groups by month start in Asia/Kolkata timezone.
     */
    @Query(value = """
            SELECT
                CAST(DATE_TRUNC('month', sp.paid_at AT TIME ZONE 'Asia/Kolkata') AS DATE)     AS period_start,
                COALESCE(SUM(CASE WHEN sp.status = 'COMPLETED' THEN sp.amount ELSE 0 END), 0) AS gross,
                COALESCE(SUM(CASE WHEN sp.status = 'REFUNDED'  THEN sp.amount ELSE 0 END), 0) AS refunds,
                COALESCE(COUNT(CASE WHEN sp.status = 'COMPLETED' THEN 1 END), 0)              AS tx_count
            FROM subscription_payments sp
            WHERE sp.paid_at IS NOT NULL
              AND sp.paid_at >= CAST(:fromDate AS TIMESTAMP)
              AND sp.paid_at <  CAST(:toDate   AS TIMESTAMP) + INTERVAL '1 day'
              AND sp.status IN ('COMPLETED', 'REFUNDED')
            GROUP BY CAST(DATE_TRUNC('month', sp.paid_at AT TIME ZONE 'Asia/Kolkata') AS DATE)
            ORDER BY period_start
            """,
            nativeQuery = true)
    List<RevenueTrendProjection> findRevenueTrendMonthly(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);
}
