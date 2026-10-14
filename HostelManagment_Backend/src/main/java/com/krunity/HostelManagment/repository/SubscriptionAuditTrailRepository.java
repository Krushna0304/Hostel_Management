package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.SubscriptionAuditTrail;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Subscription Audit Trail Repository
 * Tracks all subscription transitions and changes for compliance and debugging
 */
@Repository
public interface SubscriptionAuditTrailRepository extends JpaRepository<SubscriptionAuditTrail, UUID> {

    /**
     * Find audit trail for a specific subscription (paginated)
     */
    @Query("SELECT sat FROM SubscriptionAuditTrail sat WHERE sat.ownerSubscription.ownerSubscriptionId = :subscriptionId ORDER BY sat.createdAt DESC")
    Page<SubscriptionAuditTrail> findByOwnerSubscriptionId(
            @Param("subscriptionId") UUID subscriptionId,
            Pageable pageable
    );

    /**
     * Find audit trail for a specific owner (paginated)
     */
    @Query("SELECT sat FROM SubscriptionAuditTrail sat WHERE sat.owner.userId = :ownerId ORDER BY sat.createdAt DESC")
    Page<SubscriptionAuditTrail> findByOwnerId(
            @Param("ownerId") UUID ownerId,
            Pageable pageable
    );

    /**
     * Find all audit records of a specific type
     */
    @Query("SELECT sat FROM SubscriptionAuditTrail sat WHERE sat.transitionType = :type ORDER BY sat.createdAt DESC")
    List<SubscriptionAuditTrail> findByTransitionType(@Param("type") String type);

    /**
     * Find audit records for an owner of a specific type
     */
    @Query("SELECT sat FROM SubscriptionAuditTrail sat WHERE sat.owner.userId = :ownerId AND sat.transitionType = :type ORDER BY sat.createdAt DESC")
    List<SubscriptionAuditTrail> findByOwnerIdAndTransitionType(
            @Param("ownerId") UUID ownerId,
            @Param("type") String type
    );

    /**
     * Find audit records created by a specific actor
     */
    @Query("SELECT sat FROM SubscriptionAuditTrail sat WHERE sat.actor = :actor ORDER BY sat.createdAt DESC")
    List<SubscriptionAuditTrail> findByActor(@Param("actor") String actor);

    /**
     * Find audit records within a date range
     */
    @Query("SELECT sat FROM SubscriptionAuditTrail sat WHERE sat.createdAt BETWEEN :startDate AND :endDate ORDER BY sat.createdAt DESC")
    List<SubscriptionAuditTrail> findByCreatedAtBetween(
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    /**
     * Find most recent audit record for an owner
     */
    @Query("SELECT sat FROM SubscriptionAuditTrail sat WHERE sat.owner.userId = :ownerId ORDER BY sat.createdAt DESC LIMIT 1")
    SubscriptionAuditTrail findMostRecentByOwnerId(@Param("ownerId") UUID ownerId);

    /**
     * Count audit records by transition type
     */
    long countByTransitionType(String transitionType);

    @Query(value = """
            SELECT sat FROM SubscriptionAuditTrail sat JOIN sat.owner owner JOIN sat.ownerSubscription subscription
            JOIN sat.toVersion toVersion JOIN toVersion.plan toPlan
            WHERE (:ownerId IS NULL OR owner.userId = :ownerId)
              AND (:subscriptionId IS NULL OR subscription.ownerSubscriptionId = :subscriptionId)
              AND (:transitionType = '' OR sat.transitionType = :transitionType)
              AND (:actor = '' OR sat.actor = :actor)
              AND sat.createdAt >= :fromTimestamp
              AND sat.createdAt < :toTimestamp
              AND (:search = '' OR LOWER(owner.displayName) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(owner.username) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(toPlan.planName) LIKE LOWER(CONCAT('%', :search, '%')))
            """,
            countQuery = """
            SELECT COUNT(sat) FROM SubscriptionAuditTrail sat JOIN sat.owner owner JOIN sat.ownerSubscription subscription
            JOIN sat.toVersion toVersion JOIN toVersion.plan toPlan
            WHERE (:ownerId IS NULL OR owner.userId = :ownerId)
              AND (:subscriptionId IS NULL OR subscription.ownerSubscriptionId = :subscriptionId)
              AND (:transitionType = '' OR sat.transitionType = :transitionType)
              AND (:actor = '' OR sat.actor = :actor)
              AND sat.createdAt >= :fromTimestamp
              AND sat.createdAt < :toTimestamp
              AND (:search = '' OR LOWER(owner.displayName) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(owner.username) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(toPlan.planName) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<SubscriptionAuditTrail> searchForAdmin(
            @Param("ownerId") UUID ownerId,
            @Param("subscriptionId") UUID subscriptionId,
            @Param("transitionType") String transitionType,
            @Param("actor") String actor,
            @Param("fromTimestamp") LocalDateTime fromTimestamp,
            @Param("toTimestamp") LocalDateTime toTimestamp,
            @Param("search") String search,
            Pageable pageable
    );
}
