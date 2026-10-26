package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.SubscriptionPlan;
import com.krunity.HostelManagment.model.SubscriptionPlanVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SubscriptionPlanVersionRepository extends JpaRepository<SubscriptionPlanVersion, UUID> {

    List<SubscriptionPlanVersion> findByPlan(SubscriptionPlan plan);

    List<SubscriptionPlanVersion> findByPlanPlanId(UUID planId);

    Optional<SubscriptionPlanVersion> findByPlanPlanIdAndIsCurrentTrue(UUID planId);

    Optional<SubscriptionPlanVersion> findByPlanPlanIdAndVersionId(
            UUID planId,
            UUID versionId
    );

    Optional<SubscriptionPlanVersion> findTopByPlanPlanIdOrderByVersionNumberDesc(
            UUID planId
    );

    long countByIsCurrentTrue();

    long countByIsLockedTrue();

    List<SubscriptionPlanVersion> findByIsCurrentTrueAndPlan_IsActiveTrue();

    long countByPlanPlanId(UUID planId);

    @Query("""
        SELECT COALESCE(MAX(v.versionNumber), 0)
        FROM SubscriptionPlanVersion v
        WHERE v.plan.planId = :planId
    """)
    Integer findMaxVersionNumber(@Param("planId") UUID planId);
}
