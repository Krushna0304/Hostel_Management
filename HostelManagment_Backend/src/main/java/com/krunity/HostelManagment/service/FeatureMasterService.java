package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.model.FeatureMaster;
import com.krunity.HostelManagment.repository.FeatureMasterRepository;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.exception.ValidationException;
import com.krunity.HostelManagment.exception.ConflictException;
import com.krunity.HostelManagment.enums.FeatureValueType;
import com.krunity.HostelManagment.dto.FeatureStatistics;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Feature Master Service
 * Manages business logic for feature master records
 * CRUD operations, search, and feature management
 */
@Service
@Slf4j
@Transactional
public class FeatureMasterService {

    private final FeatureMasterRepository featureMasterRepository;

    public FeatureMasterService(FeatureMasterRepository featureMasterRepository) {
        this.featureMasterRepository = featureMasterRepository;
    }

    // ==================== CREATE OPERATIONS ====================

    public FeatureMaster createFeature(
            String featureCode,
            String featureName,
            String featureDescription,
            FeatureValueType valueType
    ) {
        log.info("Creating new feature - featureCode: {}, featureName: {}", featureCode, featureName);

        if (featureMasterRepository.existsByFeatureCode(featureCode)) {
            log.warn("Feature code already exists - featureCode: {}", featureCode);
            throw new ConflictException("Feature code already exists: " + featureCode);
        }

        if (featureCode == null || featureCode.isBlank()) {
            throw new ValidationException("Feature code cannot be empty");
        }
        if (featureName == null || featureName.isBlank()) {
            throw new ValidationException("Feature name cannot be empty");
        }

        FeatureMaster feature = FeatureMaster.builder()
                .featureCode(featureCode.trim())
                .featureName(featureName.trim())
                .featureDescription(featureDescription != null ? featureDescription.trim() : null)
                .valueType(valueType != null ? valueType : FeatureValueType.BOOLEAN)
                .isActive(true)
                .build();

        FeatureMaster saved = featureMasterRepository.save(feature);
        log.info("Feature created successfully - featureMasterId: {}, featureCode: {}", 
                saved.getFeatureMasterId(), saved.getFeatureCode());

        return saved;
    }

    // ==================== READ OPERATIONS ====================

    /**
     * Get feature master by ID
     * @param featureMasterId the feature master ID
     * @return feature master
     * @throws NotFoundException if not found
     */
    @Transactional(readOnly = true)
    public FeatureMaster getFeatureById(UUID featureMasterId) {
        log.debug("Fetching feature by ID - featureMasterId: {}", featureMasterId);

        return featureMasterRepository.findById(featureMasterId)
                .orElseThrow(() -> {
                    log.warn("Feature not found - featureMasterId: {}", featureMasterId);
                    return new NotFoundException("Feature not found: " + featureMasterId);
                });
    }

    /**
     * Get feature master by code
     * @param featureCode the feature code
     * @return feature master
     * @throws NotFoundException if not found
     */
    @Transactional(readOnly = true)
    public FeatureMaster getFeatureByCode(String featureCode) {
        log.debug("Fetching feature by code - featureCode: {}", featureCode);

        return featureMasterRepository.findByFeatureCode(featureCode)
                .orElseThrow(() -> {
                    log.warn("Feature not found - featureCode: {}", featureCode);
                    return new NotFoundException("Feature not found: " + featureCode);
                });
    }

    /**
     * Get all active features
     * @return list of active features
     */
    @Transactional(readOnly = true)
    public List<FeatureMaster> getAllActiveFeatures() {
        log.debug("Fetching all active features");
        return featureMasterRepository.findByIsActiveTrue();
    }

    /**
     * Get all inactive features
     * @return list of inactive features
     */
    @Transactional(readOnly = true)
    public List<FeatureMaster> getAllInactiveFeatures() {
        log.debug("Fetching all inactive features");
        return featureMasterRepository.findByIsActiveFalse();
    }

    /**
     * Get all features with pagination
     * @param pageable pagination info
     * @return page of features
     */
    @Transactional(readOnly = true)
    public Page<FeatureMaster> getAllFeatures(Pageable pageable) {
        log.debug("Fetching all features with pagination - page: {}, size: {}", 
                pageable.getPageNumber(), pageable.getPageSize());
        return featureMasterRepository.findAll(pageable);
    }

    /**
     * Get active features with pagination
     * @param pageable pagination info
     * @return page of active features
     */
    @Transactional(readOnly = true)
    public Page<FeatureMaster> getActiveFeatures(Pageable pageable) {
        log.debug("Fetching active features with pagination - page: {}, size: {}", 
                pageable.getPageNumber(), pageable.getPageSize());
        return featureMasterRepository.findByIsActiveTrue(pageable);
    }

    /**
     * Search features by name or code
     * @param search search term
     * @param pageable pagination info
     * @return page of matching features
     */
    @Transactional(readOnly = true)
    public Page<FeatureMaster> searchFeatures(String search, Pageable pageable) {
        log.debug("Searching features - search: {}", search);
        return featureMasterRepository.searchByNameOrCode(search, pageable);
    }

    /**
     * Search active features by name or code
     * @param search search term
     * @param pageable pagination info
     * @return page of matching active features
     */
    @Transactional(readOnly = true)
    public Page<FeatureMaster> searchActiveFeatures(String search, Pageable pageable) {
        log.debug("Searching active features - search: {}", search);
        return featureMasterRepository.searchByNameOrCodeAndActive(search, true, pageable);
    }

    /**
     * Get features by multiple feature codes
     * @param featureCodes list of feature codes
     * @return list of matching features
     */
    @Transactional(readOnly = true)
    public List<FeatureMaster> getFeaturesByCode(List<String> featureCodes) {
        log.debug("Fetching features by codes - count: {}", featureCodes.size());
        return featureMasterRepository.findByFeatureCodeIn(featureCodes);
    }

    // ==================== UPDATE OPERATIONS ====================

    /**
     * Update feature master record
     * @param featureMasterId the feature ID to update
     * @param featureName new feature name
     * @param featureDescription new description
     * @param valueType new value type
     * @return updated feature master
     * @throws NotFoundException if feature not found
     */
    public FeatureMaster updateFeature(
            UUID featureMasterId,
            String featureName,
            String featureDescription,
            FeatureValueType valueType
    ) {
        log.info("Updating feature - featureMasterId: {}", featureMasterId);

        FeatureMaster feature = getFeatureById(featureMasterId);

        if (featureName != null && !featureName.isBlank()) {
            feature.setFeatureName(featureName.trim());
        }
        if (featureDescription != null) {
            feature.setFeatureDescription(featureDescription.trim());
        }
        if (valueType != null) {
            feature.setValueType(valueType);
        }

        FeatureMaster updated = featureMasterRepository.save(feature);
        log.info("Feature updated successfully - featureMasterId: {}", featureMasterId);

        return updated;
    }

    // ==================== ACTIVATION/DEACTIVATION ====================

    /**
     * Activate a feature
     * @param featureMasterId the feature ID to activate
     * @return activated feature master
     * @throws NotFoundException if feature not found
     */
    public FeatureMaster activateFeature(UUID featureMasterId) {
        log.info("Activating feature - featureMasterId: {}", featureMasterId);

        FeatureMaster feature = getFeatureById(featureMasterId);

        if (Boolean.TRUE.equals(feature.getIsActive())) {
            log.warn("Feature already active - featureMasterId: {}", featureMasterId);
            throw new ConflictException("Feature is already active");
        }

        feature.setIsActive(true);
        FeatureMaster activated = featureMasterRepository.save(feature);
        log.info("Feature activated successfully - featureMasterId: {}", featureMasterId);

        return activated;
    }

    /**
     * Deactivate a feature
     * @param featureMasterId the feature ID to deactivate
     * @return deactivated feature master
     * @throws NotFoundException if feature not found
     */
    public FeatureMaster deactivateFeature(UUID featureMasterId) {
        log.info("Deactivating feature - featureMasterId: {}", featureMasterId);

        FeatureMaster feature = getFeatureById(featureMasterId);

        if (Boolean.FALSE.equals(feature.getIsActive())) {
            log.warn("Feature already inactive - featureMasterId: {}", featureMasterId);
            throw new ConflictException("Feature is already inactive");
        }

        feature.setIsActive(false);
        FeatureMaster deactivated = featureMasterRepository.save(feature);
        log.info("Feature deactivated successfully - featureMasterId: {}", featureMasterId);

        return deactivated;
    }

    /**
     * Toggle feature activation status
     * @param featureMasterId the feature ID to toggle
     * @return toggled feature master
     * @throws NotFoundException if feature not found
     */
    public FeatureMaster toggleFeatureStatus(UUID featureMasterId) {
        log.info("Toggling feature status - featureMasterId: {}", featureMasterId);

        FeatureMaster feature = getFeatureById(featureMasterId);
        feature.setIsActive(!feature.getIsActive());

        FeatureMaster toggled = featureMasterRepository.save(feature);
        log.info("Feature status toggled successfully - featureMasterId: {}, newStatus: {}", 
                featureMasterId, toggled.getIsActive());

        return toggled;
    }

    // ==================== DELETE OPERATIONS ====================
    public void deleteFeature(UUID featureMasterId) {
        log.info("Deleting feature - featureMasterId: {}", featureMasterId);

        FeatureMaster feature = getFeatureById(featureMasterId);

        // Check if feature is referenced
        if (!feature.getVersionFeatures().isEmpty()) {
            log.warn("Cannot delete feature - still referenced by {} version features", 
                    feature.getVersionFeatures().size());
            throw new ConflictException(
                "Cannot delete feature - it is referenced by " + feature.getVersionFeatures().size() + 
                " subscription plan versions"
            );
        }

        featureMasterRepository.deleteById(featureMasterId);
        log.info("Feature deleted successfully - featureMasterId: {}", featureMasterId);
    }

    // ==================== UTILITY METHODS ====================

    /**
     * Get total count of features by active status
     * @param isActive the active status
     * @return count of features
     */
    @Transactional(readOnly = true)
    public long getFeatureCount(Boolean isActive) {
        return featureMasterRepository.countByIsActive(isActive);
    }

    /**
     * Check if feature code exists
     * @param featureCode the feature code
     * @return true if exists, false otherwise
     */
    @Transactional(readOnly = true)
    public boolean featureCodeExists(String featureCode) {
        return featureMasterRepository.existsByFeatureCode(featureCode);
    }

    /**
     * Get feature statistics
     * @return map with feature statistics
     */
    @Transactional(readOnly = true)
    public FeatureStatistics getFeatureStatistics() {
        log.debug("Fetching feature statistics");

        long totalFeatures = featureMasterRepository.count();
        long activeFeatures = getFeatureCount(true);
        long inactiveFeatures = getFeatureCount(false);

        return FeatureStatistics.builder()
                .totalFeatures(totalFeatures)
                .activeFeatures(activeFeatures)
                .inactiveFeatures(inactiveFeatures)
                .build();
    }

    public List<FeatureMaster> getByFeatureMasterIdIn(List<UUID> ids){
        return featureMasterRepository.findByFeatureMasterIdIn(ids);
    }

    public FeatureMaster getFeatureByCodeWithNull(String featureCode) {
        return featureMasterRepository.findByFeatureCode(featureCode).orElse(null);
    }
}
