package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.OwnerFeatureUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Owner Feature Usage Repository
 * Tracks real-time usage counters for features
 * Provides quota enforcement data
 */
@Repository
public interface OwnerFeatureUsageRepository extends JpaRepository<OwnerFeatureUsage, UUID> {

    /**
     * Find usage for a specific owner and feature
     */
    @Query("SELECT ofu FROM OwnerFeatureUsage ofu WHERE ofu.owner.userId = :ownerId AND ofu.featureCode = :featureCode")
    Optional<OwnerFeatureUsage> findByOwnerIdAndFeatureCode(
            @Param("ownerId") UUID ownerId,
            @Param("featureCode") String featureCode
    );

    /**
     * Find all usage records for an owner
     */
    @Query("SELECT ofu FROM OwnerFeatureUsage ofu WHERE ofu.owner.userId = :ownerId")
    List<OwnerFeatureUsage> findByOwnerId(@Param("ownerId") UUID ownerId);

    /**
     * Delete all usage records for an owner
     * Used when subscription is reset or owner is deleted
     */
    void deleteByOwner_UserId(UUID ownerId);

    /**
     * Check if usage record exists
     */
    boolean existsByOwner_UserIdAndFeatureCode(UUID ownerId, String featureCode);

    /**
     * Find all features with usage > 0 (active usage)
     */
    @Query("SELECT ofu FROM OwnerFeatureUsage ofu WHERE ofu.owner.userId = :ownerId AND ofu.usedValue > 0")
    List<OwnerFeatureUsage> findActiveUsageByOwnerId(@Param("ownerId") UUID ownerId);

    /**
     * Count total features with any usage
     */
    long countByOwner_UserId(UUID ownerId);
}
