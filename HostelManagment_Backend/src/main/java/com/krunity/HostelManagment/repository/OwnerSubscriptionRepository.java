package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.OwnerSubscription;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Owner Subscription Repository
 * Queries for owner subscription data retrieval
 */
@Repository
public interface OwnerSubscriptionRepository extends JpaRepository<OwnerSubscription, UUID> {

    /**
     * Find subscription by owner ID (will return any subscription)
     */
    Optional<OwnerSubscription> findByOwner_UserId(UUID userId);

    /**
     * Find subscription by owner ID (ordered by creation date, most recent first)
     */
    @Query("SELECT os FROM OwnerSubscription os WHERE os.owner.userId = :userId ORDER BY os.createdAt DESC LIMIT 1")
    Optional<OwnerSubscription> findMostRecentByOwner_UserId(@Param("userId") UUID userId);

    /**
     * Find subscription by subscription ID and owner ID (security check)
     */
    Optional<OwnerSubscription> findByOwnerSubscriptionIdAndOwner_UserId(UUID subscriptionId, UUID userId);

    /** Serializes plan-change requests for a subscription while its pending upgrade is created or resumed. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT os FROM OwnerSubscription os WHERE os.ownerSubscriptionId = :subscriptionId")
    Optional<OwnerSubscription> findByIdForUpdate(@Param("subscriptionId") UUID subscriptionId);

    /**
     * Check if owner has active subscription
     */
    @Query("SELECT CASE WHEN COUNT(os) > 0 THEN TRUE ELSE FALSE END " +
            "FROM OwnerSubscription os WHERE os.owner.userId = :userId AND os.isActive = true")
    Boolean hasActiveSubscription(@Param("userId") UUID userId);

    /**
     * Count subscriptions by status (enum)
     */
    Long countByStatus(com.krunity.HostelManagment.enums.SubscriptionStatus status);

    /**
     * Check if subscription exists and is active
     */
    @Query("""
    SELECT CASE WHEN COUNT(os) > 0 THEN true ELSE false END
    FROM OwnerSubscription os
    WHERE os.ownerSubscriptionId = :subscriptionId
      AND os.isActive = true
""")
Boolean isSubscriptionActive(@Param("subscriptionId") UUID subscriptionId);

    /**
     * Find all active subscriptions (isActive = true)
     */
    @Query("SELECT os FROM OwnerSubscription os WHERE os.isActive = true")
    java.util.List<OwnerSubscription> findByIsActiveTrue();

    long countByIsActiveTrue();

    @Query("""
        SELECT COUNT(os) FROM OwnerSubscription os
        WHERE os.isActive = true
          AND os.endDate > :now
          AND os.endDate < :expiresBefore
        """)
    long countActiveExpiringBetween(
            @Param("now") java.time.LocalDateTime now,
            @Param("expiresBefore") java.time.LocalDateTime expiresBefore);

    @Query("""
        SELECT COUNT(os) FROM OwnerSubscription os
        WHERE os.isActive = false OR os.endDate < :now
        """)
    long countExpired(@Param("now") java.time.LocalDateTime now);

    /**
     * Find expired subscriptions (isActive = false OR endDate before given date)
     */
    @Query("SELECT os FROM OwnerSubscription os WHERE os.isActive = false OR os.endDate < :endDate")
    java.util.List<OwnerSubscription> findByIsActiveFalseOrEndDateBefore(@Param("endDate") java.time.LocalDateTime endDate);

    /**
     * Find active subscription for owner (with security check)
     */
    @Query("SELECT os FROM OwnerSubscription os WHERE os.owner.userId = :userId AND os.isActive = true")
    Optional<OwnerSubscription> findByOwner_UserIdAndIsActiveTrue(@Param("userId") UUID userId);

    /**
     * Find subscriptions by status (enum)
     */
    java.util.List<OwnerSubscription> findByStatus(com.krunity.HostelManagment.enums.SubscriptionStatus status);

    /**
     * Find active subscription by owner ID (returns null if not found)
     * Convenience method for payment integration
     */
    @Query("SELECT os FROM OwnerSubscription os WHERE os.owner.userId = :userId AND os.isActive = true")
    OwnerSubscription findActiveByOwnerId(@Param("userId") UUID userId);

    Optional<OwnerSubscription> findByProviderSubscriptionId(String providerSubscriptionId);

    /**
     * Find subscription with status check (for renewal processing)
     */
    @Query("SELECT os FROM OwnerSubscription os WHERE os.owner.userId = :userId AND os.status = :status")
    Optional<OwnerSubscription> findByOwnerAndStatus(
            @Param("userId") UUID userId,
            @Param("status") com.krunity.HostelManagment.enums.SubscriptionStatus status
    );

    @EntityGraph(attributePaths = {"owner", "version", "version.plan"})
    @Query(value = """
            SELECT os FROM OwnerSubscription os JOIN os.owner owner JOIN os.version version JOIN version.plan plan
            WHERE (:search = '' OR LOWER(owner.displayName) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(owner.username) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(plan.planName) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:planId IS NULL OR plan.planId = :planId)
              AND (:status IS NULL OR os.status = :status)
              AND (:billingCycle = '' OR UPPER(os.billingCycle) = UPPER(:billingCycle))
            """,
            countQuery = """
            SELECT COUNT(os) FROM OwnerSubscription os JOIN os.owner owner JOIN os.version version JOIN version.plan plan
            WHERE (:search = '' OR LOWER(owner.displayName) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(owner.username) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(plan.planName) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:planId IS NULL OR plan.planId = :planId)
              AND (:status IS NULL OR os.status = :status)
              AND (:billingCycle = '' OR UPPER(os.billingCycle) = UPPER(:billingCycle))
            """)
    Page<OwnerSubscription> searchForAdmin(
            @Param("search") String search,
            @Param("planId") UUID planId,
            @Param("status") com.krunity.HostelManagment.enums.SubscriptionStatus status,
            @Param("billingCycle") String billingCycle,
            Pageable pageable
    );
}
