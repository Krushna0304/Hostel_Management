package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.model.OwnerSubscription;
import com.krunity.HostelManagment.model.OwnerSubscriptionFeature;
import com.krunity.HostelManagment.model.SubscriptionPlanVersion;
import com.krunity.HostelManagment.repository.OwnerSubscriptionFeatureRepository;
import com.krunity.HostelManagment.repository.SubscriptionVersionFeatureRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Copies a version's feature snapshot to an owner's active subscription. */
@Service
@RequiredArgsConstructor
public class OwnerSubscriptionEntitlementService {

    private final SubscriptionVersionFeatureRepository versionFeatureRepository;
    private final OwnerSubscriptionFeatureRepository ownerFeatureRepository;

    /**
     * Replaces the subscription's entitlement snapshot with the selected version.
     * This is safe to call for a payment retry or repeated webhook because each
     * feature code is recreated exactly once for the subscription.
     */
    @Transactional
    public void replaceEntitlements(OwnerSubscription subscription, SubscriptionPlanVersion version) {
        ownerFeatureRepository.deleteByOwnerSubscription_OwnerSubscriptionId(
                subscription.getOwnerSubscriptionId()
        );
        ownerFeatureRepository.flush();

        var entitlements = versionFeatureRepository.findByVersionVersionId(version.getVersionId())
                .stream()
                .map(feature -> OwnerSubscriptionFeature.builder()
                        .ownerSubscription(subscription)
                        .featureCode(feature.getFeatureCode())
                        .featureName(feature.getFeatureName())
                        .valueType(feature.getValueType())
                        .isIncluded(feature.getIsIncluded())
                        .limitValue(feature.getLimitValue())
                        .isCustomized(false)
                        .build())
                .toList();

        ownerFeatureRepository.saveAll(entitlements);
    }
}
