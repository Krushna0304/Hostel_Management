package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.SubscriptionPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Admin Subscription Plan Repository
 * Custom queries for subscription plan management
 */
@Repository
public interface AdminSubscriptionPlanRepository extends JpaRepository<SubscriptionPlan, UUID> {

    /**
     * Find plan by plan slug (unique identifier)
     */
    Optional<SubscriptionPlan> findByPlanSlug(String planSlug);

    /**
     * Find all plans by active status
     */
    List<SubscriptionPlan> findByIsActive(Boolean isActive);

    /**
     * Find the default subscription plan
     */
    Optional<SubscriptionPlan> findByIsDefaultPlanTrue();

    /**
     * Search plans by name or slug with optional filters
     * Supports searching across name, slug, and description
     * Can filter by active status
     */
    @Query("SELECT p FROM SubscriptionPlan p WHERE " +
            "(:search IS NULL OR :search = '' OR " +
            "LOWER(p.planName) LIKE CONCAT('%', LOWER(:search), '%') OR " +
            "LOWER(p.planSlug) LIKE CONCAT('%', LOWER(:search), '%') OR " +
            "LOWER(p.description) LIKE CONCAT('%', LOWER(:search), '%')) AND " +
            "(:isActive IS NULL OR p.isActive = :isActive) " +
            "ORDER BY p.createdAt DESC")
    List<SubscriptionPlan> filterPlans(
            @Param("search") String search,
            @Param("isActive") Boolean isActive
    );

    /**
     * Check if slug already exists (excluding specific plan ID)
     */
    @Query("SELECT CASE WHEN COUNT(p) > 0 THEN TRUE ELSE FALSE END FROM SubscriptionPlan p " +
            "WHERE LOWER(p.planSlug) = LOWER(:slug) AND p.planId != :excludeId")
    Boolean existsSlugExcluding(@Param("slug") String slug, @Param("excludeId") UUID excludeId);

    /**
     * Check if slug exists (for create operation)
     */
    Boolean existsByPlanSlugIgnoreCase(String slug);

    /**
     * Count active plans
     */
    Long countByIsActive(Boolean isActive);
}
