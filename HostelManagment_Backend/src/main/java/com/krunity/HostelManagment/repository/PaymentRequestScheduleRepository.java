package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.enums.TransactionStatus;
import com.krunity.HostelManagment.model.PaymentRequestSchedule;
import com.krunity.HostelManagment.model.TenantPaymentPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface PaymentRequestScheduleRepository extends JpaRepository<PaymentRequestSchedule, UUID> {

    List<PaymentRequestSchedule> findByTenantPaymentPlan(TenantPaymentPlan plan);

    List<PaymentRequestSchedule> findByTenantPaymentPlan_PlanId(UUID planId);
    
    // Add ordered version for proper installment display
    @Query("SELECT prs FROM PaymentRequestSchedule prs WHERE prs.tenantPaymentPlan.planId = :planId " +
           "ORDER BY prs.installmentNumber ASC")
    List<PaymentRequestSchedule> findByTenantPaymentPlan_PlanIdOrderByInstallmentNumber(
            @Param("planId") UUID planId);

    List<PaymentRequestSchedule> findByTenantPaymentPlan_Tenant_UserId(UUID tenantId);

    List<PaymentRequestSchedule> findByPaymentStatusAndDueDateBefore(TransactionStatus status, LocalDate date);

    List<PaymentRequestSchedule> findByTenantPaymentPlan_Tenant_UserIdAndPaymentStatus(
            UUID tenantId, TransactionStatus status);
    
    List<PaymentRequestSchedule> findByTenantPaymentPlan_PlanIdAndPaymentStatusIn(
            UUID planId, List<TransactionStatus> statuses);
    
    // Add ordered version for proper installment collection priority
    @Query("SELECT prs FROM PaymentRequestSchedule prs WHERE prs.tenantPaymentPlan.planId = :planId " +
           "AND prs.paymentStatus IN :statuses " +
           "ORDER BY CASE " +
           "  WHEN prs.paymentStatus = 'OVERDUE' THEN 1 " +
           "  WHEN prs.paymentStatus = 'PARTIALLY_PAID' THEN 2 " +
           "  WHEN prs.paymentStatus = 'SCHEDULED' THEN 3 " +
           "  ELSE 4 END, " +
           "prs.dueDate ASC")
    List<PaymentRequestSchedule> findByTenantPaymentPlan_PlanIdAndPaymentStatusInOrderByPriorityAndDueDate(
            @Param("planId") UUID planId, @Param("statuses") List<TransactionStatus> statuses);
    
    List<PaymentRequestSchedule> findByDueDateAndPaymentStatusIn(LocalDate dueDate, List<TransactionStatus> statuses);
    
    List<PaymentRequestSchedule> findByDueDateBeforeAndPaymentStatusIn(LocalDate dueDate, List<TransactionStatus> statuses);
    
    // ─── ADMIN REPORTS OPTIMIZED QUERIES ────────────────────────────────────────
    
    /**
     * Find payments by paid date range for revenue reports
     * More efficient than findAll() + stream filter
     */
    @Query("SELECT prs FROM PaymentRequestSchedule prs " +
           "WHERE prs.paidAt IS NOT NULL " +
           "AND CAST(prs.paidAt AS date) >= :dateFrom " +
           "AND CAST(prs.paidAt AS date) <= :dateTo")
    List<PaymentRequestSchedule> findByPaidAtBetween(
            @Param("dateFrom") LocalDate dateFrom,
            @Param("dateTo") LocalDate dateTo);
    
    /**
     * Find payments by paid date range and owner for revenue reports
     */
    @Query("SELECT prs FROM PaymentRequestSchedule prs " +
           "WHERE prs.paidAt IS NOT NULL " +
           "AND CAST(prs.paidAt AS date) >= :dateFrom " +
           "AND CAST(prs.paidAt AS date) <= :dateTo " +
           "AND prs.tenantPaymentPlan.roomAllotment.room.hostel.owner.userId = :ownerId")
    List<PaymentRequestSchedule> findByPaidAtBetweenAndOwner(
            @Param("dateFrom") LocalDate dateFrom,
            @Param("dateTo") LocalDate dateTo,
            @Param("ownerId") UUID ownerId);
    
    /**
     * Find payments by due date or paid date range for payment reports
     */
    @Query("SELECT prs FROM PaymentRequestSchedule prs " +
           "WHERE (COALESCE(CAST(prs.paidAt AS date), prs.dueDate) >= :dateFrom) " +
           "AND (COALESCE(CAST(prs.paidAt AS date), prs.dueDate) <= :dateTo)")
    List<PaymentRequestSchedule> findByDateRange(
            @Param("dateFrom") LocalDate dateFrom,
            @Param("dateTo") LocalDate dateTo);
    
    /**
     * Find payments by due date range for collection reports
     */
    @Query("SELECT prs FROM PaymentRequestSchedule prs " +
           "WHERE prs.dueDate >= :dateFrom " +
           "AND prs.dueDate <= :dateTo")
    List<PaymentRequestSchedule> findByDueDateBetween(
            @Param("dateFrom") LocalDate dateFrom,
            @Param("dateTo") LocalDate dateTo);
    
    /**
     * Find payments by due date range and owner for collection reports
     */
    @Query("SELECT prs FROM PaymentRequestSchedule prs " +
           "WHERE prs.dueDate >= :dateFrom " +
           "AND prs.dueDate <= :dateTo " +
           "AND prs.tenantPaymentPlan.roomAllotment.room.hostel.owner.userId = :ownerId")
    List<PaymentRequestSchedule> findByDueDateBetweenAndOwner(
            @Param("dateFrom") LocalDate dateFrom,
            @Param("dateTo") LocalDate dateTo,
            @Param("ownerId") UUID ownerId);

    // ─── OWNER DASHBOARD QUERIES ─────────────────────────────────────────────

    @Query("""
            SELECT COALESCE(SUM(prs.paidAmount), 0)
            FROM PaymentRequestSchedule prs
            WHERE prs.paymentStatus = :completedStatus
              AND prs.paidAt >= :from AND prs.paidAt < :toExclusive
              AND prs.tenantPaymentPlan.roomAllotment.room.hostel.owner.userId = :ownerId
              AND (:hostelId IS NULL OR prs.tenantPaymentPlan.roomAllotment.room.hostel.hostelId = :hostelId)
            """)
    Long sumCompletedPaymentsForOwnerDashboard(
            @Param("ownerId") UUID ownerId,
            @Param("hostelId") UUID hostelId,
            @Param("from") LocalDateTime from,
            @Param("toExclusive") LocalDateTime toExclusive,
            @Param("completedStatus") TransactionStatus completedStatus);

    @Query("""
            SELECT CAST(prs.paidAt AS date), COALESCE(SUM(prs.paidAmount), 0)
            FROM PaymentRequestSchedule prs
            WHERE prs.paymentStatus = :completedStatus
              AND prs.paidAt >= :from AND prs.paidAt < :toExclusive
              AND prs.tenantPaymentPlan.roomAllotment.room.hostel.owner.userId = :ownerId
              AND (:hostelId IS NULL OR prs.tenantPaymentPlan.roomAllotment.room.hostel.hostelId = :hostelId)
            GROUP BY CAST(prs.paidAt AS date)
            ORDER BY CAST(prs.paidAt AS date)
            """)
    List<Object[]> sumCompletedPaymentsByDayForOwnerDashboard(
            @Param("ownerId") UUID ownerId,
            @Param("hostelId") UUID hostelId,
            @Param("from") LocalDateTime from,
            @Param("toExclusive") LocalDateTime toExclusive,
            @Param("completedStatus") TransactionStatus completedStatus);

    @Query("""
            SELECT COALESCE(SUM(prs.amount - prs.paidAmount + prs.lateFeeApplied), 0)
            FROM PaymentRequestSchedule prs
            WHERE prs.paymentStatus IN :openStatuses
              AND prs.dueDate <= :asOf
              AND prs.tenantPaymentPlan.roomAllotment.room.hostel.owner.userId = :ownerId
              AND (:hostelId IS NULL OR prs.tenantPaymentPlan.roomAllotment.room.hostel.hostelId = :hostelId)
            """)
    Long sumOutstandingDueForOwnerDashboard(
            @Param("ownerId") UUID ownerId,
            @Param("hostelId") UUID hostelId,
            @Param("asOf") LocalDate asOf,
            @Param("openStatuses") List<TransactionStatus> openStatuses);

    @Query("""
            SELECT COALESCE(SUM(prs.amount - prs.paidAmount + prs.lateFeeApplied), 0)
            FROM PaymentRequestSchedule prs
            WHERE prs.paymentStatus IN :openStatuses
              AND prs.dueDate < :today
              AND prs.tenantPaymentPlan.roomAllotment.room.hostel.owner.userId = :ownerId
              AND (:hostelId IS NULL OR prs.tenantPaymentPlan.roomAllotment.room.hostel.hostelId = :hostelId)
            """)
    Long sumOverdueForOwnerDashboard(
            @Param("ownerId") UUID ownerId,
            @Param("hostelId") UUID hostelId,
            @Param("today") LocalDate today,
            @Param("openStatuses") List<TransactionStatus> openStatuses);

    @Query("""
            SELECT COUNT(DISTINCT prs.tenantPaymentPlan.tenant.userId)
            FROM PaymentRequestSchedule prs
            WHERE prs.paymentStatus IN :openStatuses
              AND prs.dueDate < :today
              AND prs.tenantPaymentPlan.roomAllotment.room.hostel.owner.userId = :ownerId
              AND (:hostelId IS NULL OR prs.tenantPaymentPlan.roomAllotment.room.hostel.hostelId = :hostelId)
            """)
    Long countOverdueTenantsForOwnerDashboard(
            @Param("ownerId") UUID ownerId,
            @Param("hostelId") UUID hostelId,
            @Param("today") LocalDate today,
            @Param("openStatuses") List<TransactionStatus> openStatuses);

    @Query("""
            SELECT COALESCE(SUM(prs.amount - prs.paidAmount + prs.lateFeeApplied), 0)
            FROM PaymentRequestSchedule prs
            WHERE prs.paymentStatus IN :openStatuses
              AND prs.dueDate BETWEEN :from AND :to
              AND prs.tenantPaymentPlan.roomAllotment.room.hostel.owner.userId = :ownerId
              AND (:hostelId IS NULL OR prs.tenantPaymentPlan.roomAllotment.room.hostel.hostelId = :hostelId)
            """)
    Long sumExpectedCollectionsForOwnerDashboard(
            @Param("ownerId") UUID ownerId,
            @Param("hostelId") UUID hostelId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            @Param("openStatuses") List<TransactionStatus> openStatuses);

    @Query("""
            SELECT COALESCE(SUM(prs.amount + prs.lateFeeApplied), 0),
                   COALESCE(SUM(CASE WHEN prs.paidAt IS NOT NULL AND prs.paidAt < :asOfExclusive
                                     THEN prs.paidAmount ELSE 0 END), 0)
            FROM PaymentRequestSchedule prs
            WHERE prs.dueDate BETWEEN :from AND :to
              AND prs.tenantPaymentPlan.roomAllotment.room.hostel.owner.userId = :ownerId
              AND (:hostelId IS NULL OR prs.tenantPaymentPlan.roomAllotment.room.hostel.hostelId = :hostelId)
            """)
    List<Object[]> sumDueAndAppliedForOwnerDashboard(
            @Param("ownerId") UUID ownerId,
            @Param("hostelId") UUID hostelId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            @Param("asOfExclusive") LocalDateTime asOfExclusive);

    @EntityGraph(attributePaths = {
            "tenantPaymentPlan", "tenantPaymentPlan.tenant", "tenantPaymentPlan.roomAllotment",
            "tenantPaymentPlan.roomAllotment.room", "tenantPaymentPlan.roomAllotment.room.hostel"
    })
    @Query("""
            SELECT prs FROM PaymentRequestSchedule prs
            WHERE prs.paymentStatus = :completedStatus
              AND prs.paidAt >= :from AND prs.paidAt < :toExclusive
              AND prs.tenantPaymentPlan.roomAllotment.room.hostel.owner.userId = :ownerId
              AND (:hostelId IS NULL OR prs.tenantPaymentPlan.roomAllotment.room.hostel.hostelId = :hostelId)
            ORDER BY prs.paidAt DESC
            """)
    Page<PaymentRequestSchedule> findRecentCompletedForOwnerDashboard(
            @Param("ownerId") UUID ownerId,
            @Param("hostelId") UUID hostelId,
            @Param("from") LocalDateTime from,
            @Param("toExclusive") LocalDateTime toExclusive,
            @Param("completedStatus") TransactionStatus completedStatus,
            Pageable pageable);

    @EntityGraph(attributePaths = {
            "tenantPaymentPlan", "tenantPaymentPlan.tenant", "tenantPaymentPlan.roomAllotment",
            "tenantPaymentPlan.roomAllotment.room", "tenantPaymentPlan.roomAllotment.room.hostel"
    })
    @Query("""
            SELECT prs FROM PaymentRequestSchedule prs
            WHERE prs.paymentStatus IN :openStatuses
              AND prs.dueDate < :today
              AND prs.tenantPaymentPlan.roomAllotment.room.hostel.owner.userId = :ownerId
              AND (:hostelId IS NULL OR prs.tenantPaymentPlan.roomAllotment.room.hostel.hostelId = :hostelId)
            ORDER BY prs.dueDate ASC
            """)
    Page<PaymentRequestSchedule> findOverdueForOwnerDashboard(
            @Param("ownerId") UUID ownerId,
            @Param("hostelId") UUID hostelId,
            @Param("today") LocalDate today,
            @Param("openStatuses") List<TransactionStatus> openStatuses,
            Pageable pageable);
}
