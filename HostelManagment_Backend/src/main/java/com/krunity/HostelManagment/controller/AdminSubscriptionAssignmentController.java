package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.SubscriptionAssignmentDto;
import com.krunity.HostelManagment.dto.SubscriptionAuditDto;
import com.krunity.HostelManagment.service.AdminSubscriptionAssignmentService;
import com.krunity.HostelManagment.service.SubscriptionAuditTrailService;
import com.krunity.HostelManagment.service.OwnerSubscriptionService;
import com.krunity.HostelManagment.service.AdminSubscriptionManagementService;
import com.krunity.HostelManagment.enums.SubscriptionStatus;
import com.krunity.HostelManagment.model.OwnerSubscription;
import com.krunity.HostelManagment.model.OwnerSubscriptionFeature;
import com.krunity.HostelManagment.model.SubscriptionAuditTrail;
import com.krunity.HostelManagment.model.SubscriptionVersionFeature;
import com.krunity.HostelManagment.repository.SubscriptionVersionFeatureRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Admin Subscription Assignment Controller
 * REST endpoints for admin to manage owner subscriptions
 * All endpoints require ADMIN role
 */
@RestController
@RequestMapping("/admin/subscriptions")
@Slf4j
@PreAuthorize("hasRole('ADMIN')")
public class AdminSubscriptionAssignmentController {

    private final AdminSubscriptionAssignmentService assignmentService;
    private final SubscriptionAuditTrailService auditService;
    private final OwnerSubscriptionService subscriptionService;
    private final SubscriptionVersionFeatureRepository versionFeatureRepository;
    private final AdminSubscriptionManagementService managementService;

    public AdminSubscriptionAssignmentController(
            AdminSubscriptionAssignmentService assignmentService,
            SubscriptionAuditTrailService auditService,
            OwnerSubscriptionService subscriptionService,
            SubscriptionVersionFeatureRepository versionFeatureRepository,
            AdminSubscriptionManagementService managementService
    ) {
        this.assignmentService = assignmentService;
        this.auditService = auditService;
        this.subscriptionService = subscriptionService;
        this.versionFeatureRepository = versionFeatureRepository;
        this.managementService = managementService;
    }

    /**
     * Current and historic subscription assignments, independently filterable from owner account management.
     * GET /admin/subscriptions?search=&planId=&status=&billingCycle=&page=0&size=20
     */
    @GetMapping
    public ResponseEntity<Map<String, Object>> listSubscriptions(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UUID planId,
            @RequestParam(required = false) SubscriptionStatus status,
            @RequestParam(required = false) String billingCycle,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") Sort.Direction sortDirection
    ) {
        String safeSort = switch (sortBy) {
            case "nextRenewalDate", "startDate", "createdAt", "pricePaid", "status" -> sortBy;
            default -> "createdAt";
        };
        var data = managementService.listSubscriptions(search, planId, status, billingCycle,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(sortDirection, safeSort)));
        return ResponseEntity.ok(Map.of("success", true, "data", data, "timestamp", LocalDateTime.now()));
    }

    /**
     * Cross-owner lifecycle ledger used for support, operations, and compliance.
     * GET /admin/subscriptions/activity?ownerId=&transitionType=&actor=&fromDate=&toDate=
     */
    @GetMapping("/activity")
    public ResponseEntity<Map<String, Object>> getSubscriptionActivity(
            @RequestParam(required = false) UUID ownerId,
            @RequestParam(required = false) UUID subscriptionId,
            @RequestParam(required = false) String transitionType,
            @RequestParam(required = false) String actor,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        var data = managementService.listActivity(ownerId, subscriptionId, transitionType, actor, fromDate, toDate,
                search, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt")));
        return ResponseEntity.ok(Map.of("success", true, "data", data, "timestamp", LocalDateTime.now()));
    }

    // ==================== ASSIGNMENT ENDPOINTS ====================

    /**
     * Assign subscription plan version to owner
     * POST /admin/subscriptions/assign
     */
    @PostMapping("/assign")
    public ResponseEntity<Map<String, Object>> assignSubscription(
            @RequestBody SubscriptionAssignmentDto.AssignRequest request
    ) {
        log.info("Assigning subscription - ownerId: {}, versionId: {}", 
                 request.getOwnerId(), request.getVersionId());

        try {
            OwnerSubscription subscription = assignmentService.assignSubscriptionToOwner(
                    request.getOwnerId(),
                    request.getVersionId(),
                    request.getReason()
            );

            SubscriptionAssignmentDto.AssignResponse response = SubscriptionAssignmentDto.AssignResponse.builder()
                    .success(true)
                    .subscriptionId(subscription.getOwnerSubscriptionId())
                    .ownerId(subscription.getOwner().getUserId())
                    .versionId(subscription.getVersion().getVersionId())
                    .planName(subscription.getVersion().getPlan().getPlanName())
                    .status(subscription.getStatus().toString())
                    .pricePaid(subscription.getPricePaid())
                    .nextRenewalDate(subscription.getNextRenewalDate())
                    .createdAt(subscription.getCreatedAt())
                    .message("Subscription assigned successfully")
                    .build();

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("data", response);
            result.put("timestamp", LocalDateTime.now());

            return ResponseEntity.status(HttpStatus.CREATED).body(result);
        } catch (Exception e) {
            log.error("Assignment failed: {}", e.getMessage(), e);
            throw e;
        }
    }

    /**
     * Get subscription details for admin view
     * GET /admin/subscriptions/{subscriptionId}
     */
    @GetMapping("/{subscriptionId}")
    public ResponseEntity<Map<String, Object>> getSubscriptionDetails(
            @PathVariable UUID subscriptionId
    ) {
        log.info("Fetching subscription details - subscriptionId: {}", subscriptionId);

        OwnerSubscription subscription = subscriptionService.getSubscriptionById(subscriptionId);

        // Fetch features from the version via repository (they're in SubscriptionVersionFeature, not on the version itself)
        List<SubscriptionVersionFeature> versionFeatures = versionFeatureRepository.findByVersionVersionId(subscription.getVersion().getVersionId());
        
        List<SubscriptionAssignmentDto.FeatureInfo> features = versionFeatures
                .stream()
                .map(vf -> {
                    // TODO: Get owner-specific feature customization if exists
                    return SubscriptionAssignmentDto.FeatureInfo.builder()
                            .featureCode(vf.getFeatureCode())
                            .featureName(vf.getFeatureName())
                            .valueType(vf.getValueType() != null ? vf.getValueType().toString() : null)
                            .limitValue(vf.getLimitValue())
                            .isIncluded(vf.getIsIncluded())
                            .isCustomized(false)
                            .build();
                })
                .collect(Collectors.toList());

        SubscriptionAssignmentDto.SubscriptionDetails details = SubscriptionAssignmentDto.SubscriptionDetails.builder()
                .subscriptionId(subscription.getOwnerSubscriptionId())
                .ownerId(subscription.getOwner().getUserId())
                .ownerName(subscription.getOwner().getUsername())
                .ownerEmail(subscription.getOwner().getPhoneNumber())  // User model has phoneNumber, not email
                .versionId(subscription.getVersion().getVersionId())
                .planName(subscription.getVersion().getPlan().getPlanName())
                .planSlug(subscription.getVersion().getPlan().getPlanSlug())
                .pricePaid(subscription.getPricePaid())
                .billingCycle(subscription.getBillingCycle())
                .status(subscription.getStatus().toString())
                .startDate(subscription.getStartDate() == null ? null : subscription.getStartDate().toLocalDate())
                .endDate(subscription.getEndDate() == null ? null : subscription.getEndDate().toLocalDate())
                .nextRenewalDate(subscription.getNextRenewalDate())
                .autoRenew(subscription.getAutoRenew())
                .trialEndsAt(subscription.getTrialEndsAt()).gracePeriodEndsAt(subscription.getGracePeriodEndsAt())
                .suspendedAt(subscription.getSuspendedAt()).suspendedReason(subscription.getSuspendedReason())
                .cancellationRequestedAt(subscription.getCancellationRequestedAt())
                .cancellationReason(subscription.getCancellationReason())
                .features(features)
                .createdAt(subscription.getCreatedAt())
                .updatedAt(subscription.getUpdatedAt())
                .build();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", details);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    /**
     * Get features for a subscription
     * GET /admin/subscriptions/{subscriptionId}/features
     */
    @GetMapping("/{subscriptionId}/features")
    public ResponseEntity<Map<String, Object>> getSubscriptionFeatures(
            @PathVariable UUID subscriptionId
    ) {
        log.info("Fetching subscription features - subscriptionId: {}", subscriptionId);

        List<OwnerSubscriptionFeature> features = subscriptionService.getSubscriptionFeatures(subscriptionId);

        List<SubscriptionAssignmentDto.FeatureInfo> featureDtos = features.stream()
                .map(f -> SubscriptionAssignmentDto.FeatureInfo.builder()
                        .featureId(f.getOwnerSubscriptionFeatureId())
                        .featureCode(f.getFeatureCode())
                        .featureName(f.getFeatureName())
                        .valueType(f.getValueType() != null ? f.getValueType().toString() : null)
                        .limitValue(f.getLimitValue())
                        .isIncluded(f.getIsIncluded())
                        .isCustomized(f.getIsCustomized())
                        .build())
                .collect(Collectors.toList());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", featureDtos);
        result.put("count", featureDtos.size());
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    /**
     * Customize feature limit for owner subscription
     * PATCH /admin/subscriptions/{subscriptionId}/customize-feature
     */
    @PatchMapping("/{subscriptionId}/customize-feature")
    public ResponseEntity<Map<String, Object>> customizeFeature(
            @PathVariable UUID subscriptionId,
            @RequestBody SubscriptionAssignmentDto.CustomizeFeatureRequest request
    ) {
        log.info("Customizing feature - subscriptionId: {}, featureCode: {}, newLimit: {}", 
                 subscriptionId, request.getFeatureCode(), request.getLimitValue());

        try {
            OwnerSubscriptionFeature feature = assignmentService.customizeOwnerFeature(
                    subscriptionId,
                    request.getFeatureCode(),
                    request.getLimitValue()
            );

            SubscriptionAssignmentDto.CustomizeFeatureResponse response = SubscriptionAssignmentDto.CustomizeFeatureResponse.builder()
                    .success(true)
                    .subscriptionId(subscriptionId)
                    .featureCode(feature.getFeatureCode())
                    .featureName(feature.getFeatureName())
                    .limitValue(feature.getLimitValue())
                    .isCustomized(feature.getIsCustomized())
                    .appliedAt(LocalDateTime.now())
                    .message("Feature customized successfully")
                    .build();

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("data", response);
            result.put("timestamp", LocalDateTime.now());

            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("Customization failed: {}", e.getMessage(), e);
            throw e;
        }
    }

    /**
     * Deactivate/cancel subscription
     * POST /admin/subscriptions/{subscriptionId}/deactivate
     */
    @PostMapping("/{subscriptionId}/deactivate")
    public ResponseEntity<Map<String, Object>> deactivateSubscription(
            @PathVariable UUID subscriptionId,
            @RequestBody SubscriptionAssignmentDto.DeactivateRequest request
    ) {
        log.info("Deactivating subscription - subscriptionId: {}, reason: {}", 
                 subscriptionId, request.getReason());

        try {
            assignmentService.deactivateSubscription(subscriptionId, request.getReason());

            SubscriptionAssignmentDto.DeactivateResponse response = SubscriptionAssignmentDto.DeactivateResponse.builder()
                    .success(true)
                    .subscriptionId(subscriptionId)
                    .status("CANCELLED")
                    .reason(request.getReason())
                    .deactivatedAt(LocalDateTime.now())
                    .message("Subscription deactivated successfully")
                    .build();

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("data", response);
            result.put("timestamp", LocalDateTime.now());

            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("Deactivation failed: {}", e.getMessage(), e);
            throw e;
        }
    }

    // ==================== AUDIT TRAIL ENDPOINTS ====================

    /**
     * Get audit trail for a subscription
     * GET /admin/subscriptions/{subscriptionId}/audit-trail?page=0&pageSize=20
     */
    @GetMapping("/{subscriptionId}/audit-trail")
    public ResponseEntity<Map<String, Object>> getSubscriptionAuditTrail(
            @PathVariable UUID subscriptionId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        log.info("Fetching audit trail for subscription - subscriptionId: {}", subscriptionId);

        Page<SubscriptionAuditTrail> auditPage = auditService.getAuditTrail(
                subscriptionId,
                PageRequest.of(page, pageSize)
        );

        List<SubscriptionAuditDto.AuditEventDto> events = auditPage.getContent().stream()
                .map(audit -> SubscriptionAuditDto.AuditEventDto.builder()
                        .auditId(audit.getAuditId())
                        .subscriptionId(audit.getOwnerSubscription().getOwnerSubscriptionId())
                        .ownerId(audit.getOwner().getUserId())
                        .ownerName(audit.getOwner().getUsername())
                        .transitionType(audit.getTransitionType())
                        .fromPlanName(audit.getFromVersion() != null ? audit.getFromVersion().getPlan().getPlanName() : null)
                        .toPlanName(audit.getToVersion().getPlan().getPlanName())
                        .fromPrice(audit.getFromPrice())
                        .toPrice(audit.getToPrice())
                        .proratedAmount(audit.getProratedAmount())
                        .reason(audit.getReason())
                        .actor(audit.getActor())
                        .timestamp(audit.getCreatedAt())
                        .build())
                .collect(Collectors.toList());

        SubscriptionAuditDto.AuditTrailResponse auditResponse = SubscriptionAuditDto.AuditTrailResponse.builder()
                .events(events)
                .totalElements(Math.toIntExact(auditPage.getTotalElements()))
                .totalPages(auditPage.getTotalPages())
                .currentPage(page)
                .pageSize(pageSize)
                .hasNextPage(auditPage.hasNext())
                .hasPreviousPage(auditPage.hasPrevious())
                .build();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", auditResponse);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    /**
     * Get audit trail for owner (all their subscriptions)
     * GET /admin/subscriptions/audit/owner/{ownerId}?page=0&pageSize=20
     */
    @GetMapping("/audit/owner/{ownerId}")
    public ResponseEntity<Map<String, Object>> getOwnerAuditTrail(
            @PathVariable UUID ownerId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        log.info("Fetching audit trail for owner - ownerId: {}", ownerId);

        Page<SubscriptionAuditTrail> auditPage = auditService.getOwnerAuditTrail(
                ownerId,
                PageRequest.of(page, pageSize)
        );

        List<SubscriptionAuditDto.AuditEventDto> events = auditPage.getContent().stream()
                .map(audit -> SubscriptionAuditDto.AuditEventDto.builder()
                        .auditId(audit.getAuditId())
                        .subscriptionId(audit.getOwnerSubscription().getOwnerSubscriptionId())
                        .ownerId(ownerId)
                        .ownerName(audit.getOwner().getUsername())
                        .transitionType(audit.getTransitionType())
                        .fromPlanName(audit.getFromVersion() != null ? audit.getFromVersion().getPlan().getPlanName() : null)
                        .toPlanName(audit.getToVersion().getPlan().getPlanName())
                        .fromPrice(audit.getFromPrice())
                        .toPrice(audit.getToPrice())
                        .proratedAmount(audit.getProratedAmount())
                        .reason(audit.getReason())
                        .actor(audit.getActor())
                        .timestamp(audit.getCreatedAt())
                        .build())
                .collect(Collectors.toList());

        SubscriptionAuditDto.AuditTrailResponse auditResponse = SubscriptionAuditDto.AuditTrailResponse.builder()
                .events(events)
                .totalElements(Math.toIntExact(auditPage.getTotalElements()))
                .totalPages(auditPage.getTotalPages())
                .currentPage(page)
                .pageSize(pageSize)
                .hasNextPage(auditPage.hasNext())
                .hasPreviousPage(auditPage.hasPrevious())
                .build();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", auditResponse);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }
}
