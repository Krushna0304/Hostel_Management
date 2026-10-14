package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.FeatureMaster;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for FeatureMaster entity
 * Manages database operations for feature master records
 */
@Repository
public interface FeatureMasterRepository extends JpaRepository<FeatureMaster, UUID> {

    /**
     * Find feature master by feature code (unique identifier)
     * @param featureCode the feature code
     * @return Optional containing the feature master if found
     */
    Optional<FeatureMaster> findByFeatureCode(String featureCode);

    /**
     * Check if feature code exists
     * @param featureCode the feature code
     * @return true if exists, false otherwise
     */
    boolean existsByFeatureCode(String featureCode);

    /**
     * Find all active features
     * @return list of active features
     */
    List<FeatureMaster> findByIsActiveTrue();

    /**
     * Find all inactive features
     * @return list of inactive features
     */
    List<FeatureMaster> findByIsActiveFalse();

    /**
     * Find active features with pagination
     * @param pageable pagination info
     * @return page of active features
     */
    Page<FeatureMaster> findByIsActiveTrue(Pageable pageable);

    /**
     * Find all features with pagination
     * @param pageable pagination info
     * @return page of features
     */
    Page<FeatureMaster> findAll(Pageable pageable);

    /**
     * Search features by feature name (case-insensitive)
     * @param featureName the feature name to search
     * @param pageable pagination info
     * @return page of matching features
     */
    @Query("SELECT f FROM FeatureMaster f WHERE LOWER(f.featureName) LIKE LOWER(CONCAT('%', :featureName, '%'))")
    Page<FeatureMaster> searchByFeatureName(@Param("featureName") String featureName, Pageable pageable);

    /**
     * Search features by feature code (case-insensitive)
     * @param featureCode the feature code to search
     * @param pageable pagination info
     * @return page of matching features
     */
    @Query("SELECT f FROM FeatureMaster f WHERE LOWER(f.featureCode) LIKE LOWER(CONCAT('%', :featureCode, '%'))")
    Page<FeatureMaster> searchByFeatureCode(@Param("featureCode") String featureCode, Pageable pageable);

    /**
     * Get feature count by active status
     * @param isActive the active status
     * @return count of features with given status
     */
    long countByIsActive(Boolean isActive);

    /**
     * Find features by multiple feature codes
     * @param featureCodes list of feature codes
     * @return list of matching features
     */
    List<FeatureMaster> findByFeatureCodeIn(List<String> featureCodes);

    /**
     * Search features with multiple criteria
     * @param search search term (matches name or code)
     * @param isActive active status filter
     * @param pageable pagination info
     * @return page of matching features
     */
    @Query("SELECT f FROM FeatureMaster f WHERE " +
           "(LOWER(f.featureName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(f.featureCode) LIKE LOWER(CONCAT('%', :search, '%'))) AND " +
           "f.isActive = :isActive")
    Page<FeatureMaster> searchByNameOrCodeAndActive(
        @Param("search") String search,
        @Param("isActive") Boolean isActive,
        Pageable pageable
    );

    /**
     * Search features with multiple criteria (all statuses)
     * @param search search term (matches name or code)
     * @param pageable pagination info
     * @return page of matching features
     */
    @Query("SELECT f FROM FeatureMaster f WHERE " +
           "(LOWER(f.featureName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(f.featureCode) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<FeatureMaster> searchByNameOrCode(
        @Param("search") String search,
        Pageable pageable
    );

    List<FeatureMaster> findByFeatureMasterIdIn(List<UUID> featureMasterIds);
}
