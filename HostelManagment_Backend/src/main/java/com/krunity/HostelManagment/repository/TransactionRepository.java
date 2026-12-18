package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.enums.TransactionStatus;
import com.krunity.HostelManagment.model.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface TransactionRepository extends JpaRepository<Transaction, UUID> {

    List<Transaction> findByPlanId_PlanId(UUID planId);

    List<Transaction> findByFromUser_UserId(UUID userId);

    List<Transaction> findByToUser_UserId(UUID userId);

    List<Transaction> findByTransactionIdIn(List<UUID> transactionIds);

    List<Transaction> findByFromUser_UserIdAndStatus(UUID userId, TransactionStatus status);

    /** All transactions where the user is either the sender or the receiver, newest first */
    @Query("SELECT t FROM Transaction t WHERE t.fromUser.userId = :userId OR t.toUser.userId = :userId ORDER BY t.createdAt DESC")
    List<Transaction> findAllByUserId(@Param("userId") UUID userId);
    
    // Admin analytics queries
    @Query("SELECT t FROM Transaction t WHERE t.status = :status AND t.createdAt > :fromDate")
    List<Transaction> findByStatusAndCreatedAtAfter(@Param("status") TransactionStatus status, @Param("fromDate") LocalDateTime fromDate);
    
    @Query("SELECT t FROM Transaction t WHERE t.createdAt BETWEEN :startDate AND :endDate AND t.status = :status")
    List<Transaction> findByCreatedAtBetweenAndStatus(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate, @Param("status") TransactionStatus status);
    
    @Query("SELECT t FROM Transaction t WHERE t.createdAt > :fromDate ORDER BY t.createdAt DESC")
    List<Transaction> findByCreatedAtAfterOrderByCreatedAtDesc(@Param("fromDate") LocalDateTime fromDate);

    @EntityGraph(attributePaths = "fromUser")
    List<Transaction> findTop10ByCreatedAtAfterOrderByCreatedAtDesc(LocalDateTime fromDate);

    long countByCreatedAtAfter(LocalDateTime fromDate);

    @Query(value = """
            SELECT CAST(t.created_at AS DATE),
                   COALESCE(SUM(CASE WHEN t.status = 'COMPLETED' THEN t.amount ELSE 0 END), 0),
                   COUNT(CASE WHEN t.status = 'COMPLETED' THEN 1 END)
            FROM transactions t
            WHERE t.created_at >= :fromDate
              AND t.created_at < :toDate
            GROUP BY CAST(t.created_at AS DATE)
            ORDER BY CAST(t.created_at AS DATE)
            """, nativeQuery = true)
    List<Object[]> getDailyRevenueAndTransactionCounts(
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate);

    /** Payment method totals for completed installment schedules in an owner dashboard period. */
    @Query("""
            SELECT t.mode, COALESCE(SUM(t.amount), 0)
            FROM Transaction t
            WHERE t.transactionId IN (
                SELECT prs.transactionId FROM PaymentRequestSchedule prs
                WHERE prs.paymentStatus = :completedStatus
                  AND prs.paidAt >= :from AND prs.paidAt < :toExclusive
                  AND prs.transactionId IS NOT NULL
                  AND prs.tenantPaymentPlan.roomAllotment.room.hostel.owner.userId = :ownerId
                  AND (:hostelId IS NULL OR prs.tenantPaymentPlan.roomAllotment.room.hostel.hostelId = :hostelId)
            )
            GROUP BY t.mode
            """)
    List<Object[]> sumCompletedInstallmentPaymentsByModeForOwnerDashboard(
            @Param("ownerId") UUID ownerId,
            @Param("hostelId") UUID hostelId,
            @Param("from") LocalDateTime from,
            @Param("toExclusive") LocalDateTime toExclusive,
            @Param("completedStatus") TransactionStatus completedStatus);
}

