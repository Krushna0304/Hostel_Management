package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.OwnerSubscription;
import com.krunity.HostelManagment.model.SubscriptionAuditTrail;
import com.krunity.HostelManagment.model.SubscriptionPlanVersion;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.OwnerSubscriptionRepository;
import com.krunity.HostelManagment.repository.SubscriptionAuditTrailRepository;
import com.krunity.HostelManagment.repository.SubscriptionPlanVersionRepository;
import com.krunity.HostelManagment.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Subscription Audit Trail Service
 * Centralized logging for all subscription transitions and state changes
 * Provides audit history queries for compliance and debugging
 */
@Service
@Slf4j
@Transactional
public class SubscriptionAuditTrailService {

    private final SubscriptionAuditTrailRepository auditTrailRepository;
    private final UserRepository userRepository;
    private final OwnerSubscriptionRepository ownerSubscriptionRepository;
    private final SubscriptionPlanVersionRepository versionRepository;

    public SubscriptionAuditTrailService(
            SubscriptionAuditTrailRepository auditTrailRepository,
            UserRepository userRepository,
            OwnerSubscriptionRepository ownerSubscriptionRepository,
            SubscriptionPlanVersionRepository versionRepository
    ) {
        this.auditTrailRepository = auditTrailRepository;
        this.userRepository = userRepository;
        this.ownerSubscriptionRepository = ownerSubscriptionRepository;
        this.versionRepository = versionRepository;
    }

    /**
     * Log a subscription transition event
     * This is the main method for recording all subscription changes
     * Records the complete history of a subscription's lifecycle
     */
    public SubscriptionAuditTrail logTransition(
            UUID ownerSubscriptionId,
            UUID ownerId,
            String transitionType,
            UUID fromVersionId,
            UUID toVersionId,
            BigDecimal fromPrice,
            BigDecimal toPrice,
            BigDecimal proratedAmount,
            String reason,
            String actor
    ) {
        log.info("Logging subscription transition - subscriptionId: {}, type: {}, actor: {}", 
                 ownerSubscriptionId, transitionType, actor);

        // Fetch owner
        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new NotFoundException("Owner with ID " + ownerId + " not found"));

        // Fetch owner subscription
        OwnerSubscription ownerSubscription = ownerSubscriptionRepository.findById(ownerSubscriptionId)
                .orElseThrow(() -> new NotFoundException("Owner subscription with ID " + ownerSubscriptionId + " not found"));

        // Fetch to version (always required)
        SubscriptionPlanVersion toVersion = versionRepository.findById(toVersionId)
                .orElseThrow(() -> new NotFoundException("Subscription plan version " + toVersionId + " not found"));

        // Fetch from version (nullable for CREATED transitions)
        SubscriptionPlanVersion fromVersion = null;
        if (fromVersionId != null) {
            fromVersion = versionRepository.findById(fromVersionId)
                    .orElseThrow(() -> new NotFoundException("Subscription plan version " + fromVersionId + " not found"));
        }

        // `to_price` is a database invariant. State-only events (for example a
        // cancellation) may not supply a new price, so retain the current paid
        // price rather than attempting to persist a null audit value.
        BigDecimal resolvedToPrice = toPrice != null ? toPrice : ownerSubscription.getPricePaid();
        if (resolvedToPrice == null) {
            resolvedToPrice = BigDecimal.ZERO;
        }

        // Build and persist audit trail
        SubscriptionAuditTrail audit = SubscriptionAuditTrail.builder()
                .ownerSubscription(ownerSubscription)
                .owner(owner)
                .transitionType(transitionType)
                .fromVersion(fromVersion)
                .toVersion(toVersion)
                .fromPrice(fromPrice)
                .toPrice(resolvedToPrice)
                .proratedAmount(proratedAmount)
                .reason(reason)
                .actor(actor)
                .build();

        audit = auditTrailRepository.save(audit);

        log.debug("Audit trail recorded - auditId: {}, type: {}, owner: {}, actor: {}", 
                 audit.getAuditId(), transitionType, ownerId, actor);

        return audit;
    }

    /**
     * Get audit trail for a specific subscription (paginated)
     */
    @Transactional(readOnly = true)
    public Page<SubscriptionAuditTrail> getAuditTrail(UUID ownerSubscriptionId, Pageable pageable) {
        log.info("Fetching audit trail for subscription - subscriptionId: {}", ownerSubscriptionId);
        return auditTrailRepository.findByOwnerSubscriptionId(ownerSubscriptionId, pageable);
    }

    /**
     * Get complete audit trail for an owner
     */
    @Transactional(readOnly = true)
    public Page<SubscriptionAuditTrail> getOwnerAuditTrail(UUID ownerId, Pageable pageable) {
        log.info("Fetching audit trail for owner - ownerId: {}", ownerId);
        return auditTrailRepository.findByOwnerId(ownerId, pageable);
    }

    /**
     * Get transition history for a subscription
     */
    @Transactional(readOnly = true)
    public List<SubscriptionAuditTrail> getTransitionHistory(UUID ownerSubscriptionId) {
        log.debug("Fetching transition history for subscription - subscriptionId: {}", ownerSubscriptionId);
        
        Page<SubscriptionAuditTrail> page = auditTrailRepository.findByOwnerSubscriptionId(
                ownerSubscriptionId, 
                org.springframework.data.domain.PageRequest.of(0, Integer.MAX_VALUE)
        );
        return page.getContent();
    }

    /**
     * Get all transitions of a specific type
     */
    @Transactional(readOnly = true)
    public List<SubscriptionAuditTrail> findByTransitionType(String transitionType) {
        log.debug("Fetching transitions by type - type: {}", transitionType);
        return auditTrailRepository.findByTransitionType(transitionType);
    }

    /**
     * Get most recent audit event for owner
     */
    @Transactional(readOnly = true)
    public SubscriptionAuditTrail getMostRecentEvent(UUID ownerId) {
        log.debug("Fetching most recent audit event for owner - ownerId: {}", ownerId);
        return auditTrailRepository.findMostRecentByOwnerId(ownerId);
    }

    /**
     * Count transitions by type
     */
    @Transactional(readOnly = true)
    public long countTransitionsByType(String transitionType) {
        log.debug("Counting transitions by type - type: {}", transitionType);
        return auditTrailRepository.countByTransitionType(transitionType);
    }
}
