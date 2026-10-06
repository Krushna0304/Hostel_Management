package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.OwnerSubscriptionFeature;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Owner Subscription Feature Repository
 * Manages features assigned to a specific owner's subscription
 * Features can be customized per owner (limit overrides)
 */
@Repository
public interface OwnerSubscriptionFeatureRepository extends JpaRepository<OwnerSubscriptionFeature, UUID> {

    /**
     * Find all features for an owner's subscription
     */
    @Query("SELECT osf FROM OwnerSubscriptionFeature osf WHERE osf.ownerSubscription.ownerSubscriptionId = :subscriptionId")
    List<OwnerSubscriptionFeature> findByOwnerSubscriptionId(@Param("subscriptionId") UUID subscriptionId);

    /**
     * Find a specific feature for an owner's subscription
     */
    @Query("SELECT osf FROM OwnerSubscriptionFeature osf WHERE osf.ownerSubscription.ownerSubscriptionId = :subscriptionId AND osf.featureCode = :featureCode")
    Optional<OwnerSubscriptionFeature> findByOwnerSubscriptionIdAndFeatureCode(
            @Param("subscriptionId") UUID subscriptionId,
            @Param("featureCode") String featureCode
    );

    /**
     * Find all customized features for an owner's subscription
     */
    @Query("SELECT osf FROM OwnerSubscriptionFeature osf WHERE osf.ownerSubscription.ownerSubscriptionId = :subscriptionId AND osf.isCustomized = true")
    List<OwnerSubscriptionFeature> findCustomizedByOwnerSubscriptionId(@Param("subscriptionId") UUID subscriptionId);

    /**
     * Find all included features for an owner's subscription
     */
    @Query("SELECT osf FROM OwnerSubscriptionFeature osf WHERE osf.ownerSubscription.ownerSubscriptionId = :subscriptionId AND osf.isIncluded = true")
    List<OwnerSubscriptionFeature> findIncludedByOwnerSubscriptionId(@Param("subscriptionId") UUID subscriptionId);

    /**
     * Delete all features for an owner's subscription
     * Used when subscription is transitioned or cancelled
     */
    void deleteByOwnerSubscription_OwnerSubscriptionId(UUID subscriptionId);

    /**
     * Check if a feature exists for an owner's subscription
     */
    boolean existsByOwnerSubscription_OwnerSubscriptionIdAndFeatureCode(UUID subscriptionId, String featureCode);

    /**
     * Count features for an owner's subscription
     */
    long countByOwnerSubscription_OwnerSubscriptionId(UUID subscriptionId);
}
