package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.SubscriptionVersionFeature;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SubscriptionVersionFeatureRepository
        extends JpaRepository<SubscriptionVersionFeature, UUID> {

    List<SubscriptionVersionFeature> findByVersionVersionId(UUID versionId);

    Optional<SubscriptionVersionFeature> findByVersionVersionIdAndFeatureCode(
            UUID versionId,
            String featureCode
    );

    long countByVersionVersionId(UUID versionId);

    long countByVersionVersionIdAndIsIncludedTrue(UUID versionId);

    void deleteByVersionVersionId(UUID versionId);
}