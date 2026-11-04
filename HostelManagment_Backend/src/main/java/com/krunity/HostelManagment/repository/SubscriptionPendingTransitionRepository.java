package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.SubscriptionPendingTransition;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Subscription Pending Transition Repository
 * Manages scheduled subscription changes (downgrades, pending upgrades)
 * Used for processing transitions at billing cycle boundaries
 */
@Repository
public interface SubscriptionPendingTransitionRepository extends JpaRepository<SubscriptionPendingTransition, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM SubscriptionPendingTransition t WHERE t.transitionId = :transitionId")
    Optional<SubscriptionPendingTransition> findByIdForUpdate(@Param("transitionId") UUID transitionId);

    /**
     * Find pending transitions for an owner
     */
    @Query("SELECT spt FROM SubscriptionPendingTransition spt WHERE spt.owner.userId = :ownerId AND spt.status IN ('PENDING', 'PENDING_PAYMENT')")
    List<SubscriptionPendingTransition> findByOwnerIdAndStatus(@Param("ownerId") UUID ownerId);

    @Query("SELECT t FROM SubscriptionPendingTransition t WHERE t.ownerSubscription.ownerSubscriptionId = :subscriptionId AND t.status IN ('PENDING', 'PENDING_PAYMENT')")
    List<SubscriptionPendingTransition> findOpenByOwnerSubscriptionId(@Param("subscriptionId") UUID subscriptionId);

    /** Locks the effective row so two browser requests cannot create conflicting transitions. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM SubscriptionPendingTransition t WHERE t.ownerSubscription.ownerSubscriptionId = :subscriptionId AND t.status IN ('PENDING', 'PENDING_PAYMENT')")
    List<SubscriptionPendingTransition> findOpenByOwnerSubscriptionIdForUpdate(@Param("subscriptionId") UUID subscriptionId);

    /**
     * Find all pending transitions for an owner (including cancelled and applied)
     */
    @Query("SELECT spt FROM SubscriptionPendingTransition spt WHERE spt.owner.userId = :ownerId")
    List<SubscriptionPendingTransition> findByOwnerId(@Param("ownerId") UUID ownerId);

    /**
     * Find pending transitions due for processing (scheduled date <= today)
     */
    @Query("SELECT spt FROM SubscriptionPendingTransition spt WHERE spt.scheduledDate <= :date AND spt.status = 'PENDING' AND spt.isConfirmed = true")
    List<SubscriptionPendingTransition> findDueForProcessing(@Param("date") LocalDate date);

    /**
     * Find pending transitions for a specific subscription
     */
    @Query("SELECT spt FROM SubscriptionPendingTransition spt WHERE spt.ownerSubscription.ownerSubscriptionId = :subscriptionId AND spt.status = 'PENDING'")
    Optional<SubscriptionPendingTransition> findPendingByOwnerSubscriptionId(@Param("subscriptionId") UUID subscriptionId);

    @Query("SELECT t FROM SubscriptionPendingTransition t WHERE t.ownerSubscription.ownerSubscriptionId = :subscriptionId AND t.transitionType = 'UPGRADE' AND t.status = 'PENDING_PAYMENT'")
    Optional<SubscriptionPendingTransition> findPendingUpgradeByOwnerSubscriptionId(@Param("subscriptionId") UUID subscriptionId);

    @Query("SELECT t FROM SubscriptionPendingTransition t WHERE t.ownerSubscription.ownerSubscriptionId = :subscriptionId AND t.transitionType = 'BILLING_CYCLE_CHANGE' AND t.status IN ('PENDING', 'PENDING_PAYMENT')")
    Optional<SubscriptionPendingTransition> findPendingBillingCycleChangeByOwnerSubscriptionId(@Param("subscriptionId") UUID subscriptionId);

    @Query("SELECT t FROM SubscriptionPendingTransition t WHERE t.ownerSubscription.ownerSubscriptionId IN :subscriptionIds AND t.status IN ('PENDING', 'PENDING_PAYMENT')")
    List<SubscriptionPendingTransition> findOpenByOwnerSubscriptionIds(@Param("subscriptionIds") List<UUID> subscriptionIds);

    /**
     * Find transitions of specific type for an owner
     */
    @Query("SELECT spt FROM SubscriptionPendingTransition spt WHERE spt.owner.userId = :ownerId AND spt.transitionType = :type AND spt.status = 'PENDING'")
    Optional<SubscriptionPendingTransition> findByOwnerIdAndTransitionTypeAndStatus(
            @Param("ownerId") UUID ownerId,
            @Param("type") String type
    );

    /**
     * Find all transitions (for audit/monitoring)
     */
    @Query("SELECT spt FROM SubscriptionPendingTransition spt WHERE spt.status = :status")
    List<SubscriptionPendingTransition> findByStatus(@Param("status") String status);

    /**
     * Check if a pending transition exists for owner
     */
    boolean existsByOwner_UserIdAndStatus(UUID ownerId, String status);

    /**
     * Count pending transitions due for processing
     */
    long countByScheduledDateBeforeAndStatus(LocalDate date, String status);
}
