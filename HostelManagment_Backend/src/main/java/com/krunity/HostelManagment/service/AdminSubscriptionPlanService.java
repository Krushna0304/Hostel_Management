package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.AdminSubscriptionPlanDto;
import com.krunity.HostelManagment.enums.FeatureValueType;
import com.krunity.HostelManagment.exception.AlreadyExistException;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.exception.ValidationException;
import com.krunity.HostelManagment.model.FeatureMaster;
import com.krunity.HostelManagment.model.SubscriptionPlan;
import com.krunity.HostelManagment.model.SubscriptionPlanVersion;
import com.krunity.HostelManagment.model.SubscriptionVersionFeature;
import com.krunity.HostelManagment.repository.AdminSubscriptionPlanRepository;
import com.krunity.HostelManagment.repository.SubscriptionPlanVersionRepository;
import com.krunity.HostelManagment.repository.SubscriptionVersionFeatureRepository;
import com.krunity.HostelManagment.util.UtilClass;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
@Transactional
public class AdminSubscriptionPlanService {

    private final AdminSubscriptionPlanRepository planRepository;
    private final SubscriptionPlanVersionRepository versionRepository;
    private final SubscriptionVersionFeatureRepository featureRepository;
    private final FeatureMasterService featureMasterService;

    public AdminSubscriptionPlanService(
            AdminSubscriptionPlanRepository planRepository,
            SubscriptionPlanVersionRepository versionRepository,
            SubscriptionVersionFeatureRepository featureRepository,
            FeatureMasterService featureMasterService
    ) {
        this.planRepository = planRepository;
        this.versionRepository = versionRepository;
        this.featureRepository = featureRepository;
        this.featureMasterService = featureMasterService;
    }

    @Transactional(readOnly = true)
    public AdminSubscriptionPlanDto.PlanListResponse listPlans(
            AdminSubscriptionPlanDto.PlanFilter filter,
            String token
    ) {
        List<SubscriptionPlan> allPlans = planRepository.filterPlans(
                filter.getSearch(),
                filter.getIsActive()
        );

        allPlans = applySorting(
                allPlans,
                filter.getSortBy(),
                filter.getSortDirection()
        );

        int pageNumber = filter.getPageNumber() != null
                ? Math.max(filter.getPageNumber(), 0)
                : 0;

        int pageSize = filter.getPageSize() != null
                ? Math.max(filter.getPageSize(), 1)
                : 10;

        int totalElements = allPlans.size();
        int totalPages = totalElements == 0
                ? 0
                : (int) Math.ceil((double) totalElements / pageSize);

        if (pageNumber >= totalPages && totalPages > 0) {
            pageNumber = totalPages - 1;
        }

        int startIndex = pageNumber * pageSize;
        int endIndex = Math.min(startIndex + pageSize, totalElements);

        List<SubscriptionPlan> paginatedPlans =
                startIndex < totalElements
                        ? allPlans.subList(startIndex, endIndex)
                        : Collections.emptyList();

        List<AdminSubscriptionPlanDto.PlanSummary> summaries =
                paginatedPlans.stream()
                        .map(this::convertToPlanSummary)
                        .collect(Collectors.toList());

        return AdminSubscriptionPlanDto.PlanListResponse.builder()
                .plans(summaries)
                .totalElements(totalElements)
                .totalPages(totalPages)
                .currentPage(pageNumber)
                .pageSize(pageSize)
                .hasNextPage(endIndex < totalElements)
                .hasPreviousPage(pageNumber > 0)
                .build();
    }

    @Transactional (readOnly = true)
    public AdminSubscriptionPlanDto.PlanDetail getPlanDetail(UUID planId) {

        SubscriptionPlan plan = getPlan(planId);

        return convertToPlanDetail(plan);
    }

    public AdminSubscriptionPlanDto.ActionResponse createPlan(
            AdminSubscriptionPlanDto.CreatePlanRequest request,
            String token
    ) {
        validateCreatePlanRequest(request);

        String slug = request.getSlug().trim().toLowerCase();

        if (planRepository.existsByPlanSlugIgnoreCase(slug)) {
            throw new AlreadyExistException(
                    "Plan slug already exists: " + slug
            );
        }

        SubscriptionPlan plan = new SubscriptionPlan();

        plan.setPlanName(request.getName().trim());
        plan.setPlanSlug(slug);
        plan.setDescription(request.getDescription());
        plan.setIsActive(true);
        plan.setIsDefaultPlan(
                Boolean.TRUE.equals(request.getIsDefaultPlan())
        );

        if (Boolean.TRUE.equals(plan.getIsDefaultPlan())) {
            removeExistingDefaultPlan();
        }

        SubscriptionPlan savedPlan = planRepository.save(plan);

        return AdminSubscriptionPlanDto.ActionResponse.builder()
                .success(true)
                .message("Subscription plan created successfully")
                .planId(savedPlan.getPlanId())
                .timestamp(LocalDateTime.now())
                .build();
    }

    public AdminSubscriptionPlanDto.ActionResponse updatePlan(
            UUID planId,
            AdminSubscriptionPlanDto.UpdatePlanRequest request,
            String token
    ) {
        SubscriptionPlan plan = getPlan(planId);

        if (request.getName() != null && !request.getName().isBlank()) {
            plan.setPlanName(request.getName().trim());
        }

        if (request.getDescription() != null) {
            plan.setDescription(request.getDescription());
        }

        if (request.getIsDefaultPlan() != null) {

            boolean makeDefault =
                    Boolean.TRUE.equals(request.getIsDefaultPlan());

            if (makeDefault &&
                    !Boolean.TRUE.equals(plan.getIsDefaultPlan())) {
                removeExistingDefaultPlan();
            }

            plan.setIsDefaultPlan(makeDefault);
        }

        planRepository.save(plan);

        return AdminSubscriptionPlanDto.ActionResponse.builder()
                .success(true)
                .message("Subscription plan updated successfully")
                .planId(planId)
                .timestamp(LocalDateTime.now())
                .build();
    }

    public AdminSubscriptionPlanDto.ActionResponse deletePlan(
            UUID planId,
            String token
    ) {
        SubscriptionPlan plan = getPlan(planId);

        List<SubscriptionPlanVersion> versions =
                versionRepository.findByPlanPlanId(planId);

        boolean hasLockedVersion = versions.stream()
                .anyMatch(v -> Boolean.TRUE.equals(v.getIsLocked()));

        if (hasLockedVersion) {
            throw new ValidationException(
                    Map.of(
                            "plan",
                            "Plan cannot be deleted because one or more versions are already assigned to owners"
                    )
            );
        }

        for (SubscriptionPlanVersion version : versions) {
            featureRepository.deleteByVersionVersionId(
                    version.getVersionId()
            );
        }

        versionRepository.deleteAll(versions);
        planRepository.delete(plan);

        return AdminSubscriptionPlanDto.ActionResponse.builder()
                .success(true)
                .message("Subscription plan deleted successfully")
                .planId(planId)
                .timestamp(LocalDateTime.now())
                .build();
    }

    public AdminSubscriptionPlanDto.ActionResponse togglePlanStatus(
            UUID planId,
            AdminSubscriptionPlanDto.ActivationRequest request,
            String token
    ) {
        SubscriptionPlan plan = getPlan(planId);

        if (request == null || request.getIsActive() == null) {
            throw new ValidationException(
                    Map.of("isActive", "Active status is required")
            );
        }

        plan.setIsActive(request.getIsActive());

        planRepository.save(plan);

        String message = Boolean.TRUE.equals(request.getIsActive())
                ? "Plan activated successfully"
                : "Plan deactivated successfully";

        return AdminSubscriptionPlanDto.ActionResponse.builder()
                .success(true)
                .message(message)
                .planId(planId)
                .timestamp(LocalDateTime.now())
                .build();
    }

    public AdminSubscriptionPlanDto.ActionResponse createPlanVersion(
            UUID planId,
            AdminSubscriptionPlanDto.CreatePlanVersionRequest request,
            String token
    ) {
        SubscriptionPlan plan = getPlan(planId);

        validateCreateVersionRequest(request);

        List<SubscriptionPlanVersion> existingVersions =
                versionRepository.findByPlanPlanId(planId);

        int versionNumber =
                existingVersions.stream()
                        .map(SubscriptionPlanVersion::getVersionNumber)
                        .filter(Objects::nonNull)
                        .max(Integer::compareTo)
                        .orElse(0) + 1;

        for (SubscriptionPlanVersion version : existingVersions) {
            if (Boolean.TRUE.equals(version.getIsCurrent())) {
                version.setIsCurrent(false);
            }
        }

        SubscriptionPlanVersion version =
                SubscriptionPlanVersion.builder()
                        .plan(plan)
                        .versionNumber(versionNumber)
                        .priceMonthly(request.getPriceMonthly())
                        .priceQuarterly(request.getPriceQuarterly())
                        .priceAnnually(request.getPriceAnnual())
                        .trialDays(
                                request.getTrialDays() != null
                                        ? request.getTrialDays()
                                        : 0
                        )
                        .gracePeriodDays(
                                request.getGracePeriodDays() != null
                                        ? request.getGracePeriodDays()
                                        : 7
                        )
                        .isCurrent(true)
                        .isLocked(false)
                        .build();

        versionRepository.save(version);

        if (request.getFeatures() != null) {
            createFeatures(version, request.getFeatures());
        }

        versionRepository.saveAll(existingVersions);

        return AdminSubscriptionPlanDto.ActionResponse.builder()
                .success(true)
                .message("Subscription plan version created successfully")
                .planId(planId)
                .versionId(version.getVersionId())
                .timestamp(LocalDateTime.now())
                .build();
    }

    public AdminSubscriptionPlanDto.PlanVersionListResponse listPlanVersions(
            UUID planId,
            Integer pageNumber,
            Integer pageSize,
            String sortBy,
            String sortDirection,
            String token
    ) {
        SubscriptionPlan plan = getPlan(planId);

        List<SubscriptionPlanVersion> versions =
                versionRepository.findByPlanPlanId(planId);

        versions = applyVersionSorting(
                versions,
                sortBy,
                sortDirection
        );

        int page = pageNumber != null
                ? Math.max(pageNumber, 0)
                : 0;

        int size = pageSize != null
                ? Math.max(pageSize, 1)
                : 10;

        int totalElements = versions.size();

        int totalPages = totalElements == 0
                ? 0
                : (int) Math.ceil((double) totalElements / size);

        if (page >= totalPages && totalPages > 0) {
            page = totalPages - 1;
        }

        int start = page * size;
        int end = Math.min(start + size, totalElements);

        List<SubscriptionPlanVersion> paginated =
                start < totalElements
                        ? versions.subList(start, end)
                        : Collections.emptyList();

        List<AdminSubscriptionPlanDto.PlanVersionSummary> result =
                paginated.stream()
                        .map(this::convertToVersionSummary)
                        .collect(Collectors.toList());

        return AdminSubscriptionPlanDto.PlanVersionListResponse.builder()
                .versions(result)
                .totalElements(totalElements)
                .totalPages(totalPages)
                .currentPage(page)
                .pageSize(size)
                .hasNextPage(end < totalElements)
                .hasPreviousPage(page > 0)
                .build();
    }

    public AdminSubscriptionPlanDto.PlanVersionDetail getPlanVersion(
            UUID planId,
            UUID versionId
    ) {
        SubscriptionPlanVersion version =
                getVersion(planId, versionId);

        return convertToVersionDetail(version);
    }

    public AdminSubscriptionPlanDto.ActionResponse updatePlanVersion(
            UUID planId,
            UUID versionId,
            AdminSubscriptionPlanDto.UpdatePlanVersionRequest request,
            String token
    ) {
        SubscriptionPlanVersion version =
                getVersion(planId, versionId);

        if (Boolean.TRUE.equals(version.getIsLocked())) {
            throw new ValidationException(
                    Map.of(
                            "version",
                            "This version is locked because it has been assigned to an owner. Create a new version instead."
                    )
            );
        }

        validateUpdateVersionRequest(request);

        version.setPriceMonthly(request.getPriceMonthly());
        version.setPriceQuarterly(request.getPriceQuarterly());
        version.setPriceAnnually(request.getPriceAnnual());

        if (request.getTrialDays() != null) {
            version.setTrialDays(request.getTrialDays());
        }

        if (request.getGracePeriodDays() != null) {
            version.setGracePeriodDays(
                    request.getGracePeriodDays()
            );
        }

        if (request.getFeatures() != null) {
            featureRepository.deleteByVersionVersionId(versionId);
            createFeatures(version, request.getFeatures());
        }

        versionRepository.save(version);

        return AdminSubscriptionPlanDto.ActionResponse.builder()
                .success(true)
                .message("Subscription plan version updated successfully")
                .planId(planId)
                .versionId(versionId)
                .timestamp(LocalDateTime.now())
                .build();
    }

    public AdminSubscriptionPlanDto.ActionResponse deletePlanVersion(
            UUID planId,
            UUID versionId,
            String token
    ) {
        SubscriptionPlanVersion version =
                getVersion(planId, versionId);

        if (Boolean.TRUE.equals(version.getIsLocked())) {
            throw new ValidationException(
                    Map.of(
                            "version",
                            "Locked versions cannot be deleted because they may be referenced by owner subscriptions"
                    )
            );
        }

        if (Boolean.TRUE.equals(version.getIsCurrent())) {
            throw new ValidationException(
                    Map.of(
                            "version",
                            "The current version cannot be deleted. Create another version and make it current first."
                    )
            );
        }

        featureRepository.deleteByVersionVersionId(versionId);
        versionRepository.delete(version);

        return AdminSubscriptionPlanDto.ActionResponse.builder()
                .success(true)
                .message("Subscription plan version deleted successfully")
                .planId(planId)
                .versionId(versionId)
                .timestamp(LocalDateTime.now())
                .build();
    }

    /**
     * Set a version as the current version for a plan
     * Only one version can be current per plan
     * @param planId UUID of the plan
     * @param request SetCurrentVersionRequest with versionId
     * @param token Auth token
     * @return ActionResponse
     */
    public AdminSubscriptionPlanDto.ActionResponse setCurrentVersion(
            UUID planId,
            AdminSubscriptionPlanDto.SetCurrentVersionRequest request,
            String token
    ) {
        if (request == null || request.getVersionId() == null) {
            throw new ValidationException(
                    Map.of("versionId", "Version ID is required")
            );
        }

        SubscriptionPlan plan = getPlan(planId);
        SubscriptionPlanVersion newCurrentVersion =
                getVersion(planId, request.getVersionId());

        // Find the current version and set it to not current
        Optional<SubscriptionPlanVersion> existingCurrent =
                versionRepository.findByPlanPlanIdAndIsCurrentTrue(planId);

        existingCurrent.ifPresent(current -> {
            current.setIsCurrent(false);
            versionRepository.save(current);
        });

        // Set the new version as current
        newCurrentVersion.setIsCurrent(true);
        versionRepository.save(newCurrentVersion);

        return AdminSubscriptionPlanDto.ActionResponse.builder()
                .success(true)
                .message("Current version updated successfully")
                .planId(planId)
                .versionId(newCurrentVersion.getVersionId())
                .timestamp(LocalDateTime.now())
                .build();
    }

    public AdminSubscriptionPlanDto.PlanStatisticsResponse getPlanStatistics(
            String token
    ) {
        List<SubscriptionPlan> plans = planRepository.findAll();

        long activePlans =
                planRepository.countByIsActive(true);

        long totalVersions =
                versionRepository.count();

        long activeVersions =
                versionRepository.countByIsCurrentTrue();

        long inUseVersions =
                versionRepository.countByIsLockedTrue();

        long customPlans =
                plans.stream()
                        .filter(p -> false)
                        .count();

        BigDecimal averageMonthlyPrice =
                calculateAverageMonthlyPrice();

        return AdminSubscriptionPlanDto.PlanStatisticsResponse.builder()
                .totalPlans(plans.size())
                .activePlans(Math.toIntExact(activePlans))
                .inactivePlans(
                        plans.size() - Math.toIntExact(activePlans)
                )
                .customPlans(Math.toIntExact(customPlans))
                .defaultPlans(
                        Math.toIntExact(
                                plans.stream()
                                        .filter(p ->
                                                Boolean.TRUE.equals(
                                                        p.getIsDefaultPlan()
                                                )
                                        )
                                        .count()
                        )
                )
                .totalVersions(Math.toIntExact(totalVersions))
                .activeVersions(Math.toIntExact(activeVersions))
                .inUseVersions(Math.toIntExact(inUseVersions))
                .totalSubscriptions(0)
                .avgPriceMonthly(averageMonthlyPrice)
                .timestamp(LocalDateTime.now())
                .build();
    }

    private SubscriptionPlan getPlan(UUID planId) {
        return planRepository.findById(planId)
                .orElseThrow(() ->
                        new NotFoundException(
                                "Subscription plan not found: " + planId
                        )
                );
    }

    private SubscriptionPlanVersion getVersion(
            UUID planId,
            UUID versionId
    ) {
        SubscriptionPlanVersion version =
                versionRepository
                        .findByPlanPlanIdAndVersionId(
                                planId,
                                versionId
                        )
                        .orElseThrow(() ->
                                new NotFoundException(
                                        "Subscription plan version not found: "
                                                + versionId
                                )
                        );

        return version;
    }

    private void removeExistingDefaultPlan() {
        planRepository.findByIsDefaultPlanTrue()
                .ifPresent(existingDefault -> {
                    existingDefault.setIsDefaultPlan(false);
                    planRepository.save(existingDefault);
                });
    }

    private void createFeatures(
            SubscriptionPlanVersion version,
            List<AdminSubscriptionPlanDto.FeatureRequest> requests
    ) {
        if (requests == null || requests.isEmpty()) {
            return;
        }

        Set<String> featureCodes = new HashSet<>();

        List<UUID> ids = requests.stream()
                .map(request -> UtilClass.parseUuid(request.getFeatureMasterId(),"FeatureMaster ID"))
                .toList();

        Map<UUID, FeatureMaster> featureMasterMap = featureMasterService.getByFeatureMasterIdIn(ids)
                .stream()
                .collect(Collectors.toMap(FeatureMaster::getFeatureMasterId, fm -> fm));

        for (AdminSubscriptionPlanDto.FeatureRequest request : requests) {

            validateFeatureRequest(request);

            FeatureMaster featureMaster = featureMasterMap.get(UtilClass.parseUuid(request.getFeatureMasterId(),"FeatureMaster ID"));
            if (featureMaster == null) {
                        throw new NotFoundException("FeatureMaster not found for ID: " + request.getFeatureMasterId());
        }

            String code =
                    request.getFeatureCode().trim().toUpperCase();

            if (!featureCodes.add(code)) {
                throw new AlreadyExistException(
                        "Duplicate feature code: " + code
                );
            }
            SubscriptionVersionFeature feature =
                    SubscriptionVersionFeature.builder()
                            .version(version)
                            .featureCode(code)
                            .featureMaster(featureMaster)
                            .featureName(request.getFeatureName().trim())
                            .featureDescription(
                                    request.getDescription()
                            )
                            .valueType(
                                    request.getValueType() != null
                                            ? request.getValueType()
                                            : FeatureValueType.BOOLEAN
                            )
                            .isIncluded(
                                    request.getIsIncluded() != null
                                            ? request.getIsIncluded()
                                            : false
                            )
                            .limitValue(request.getLimitValue())
                            .build();

            validateFeatureValue(feature);

            featureRepository.save(feature);
        }
    }

    private AdminSubscriptionPlanDto.PlanSummary convertToPlanSummary(
            SubscriptionPlan plan
    ) {
        Optional<SubscriptionPlanVersion> currentVersion =
                versionRepository.findByPlanPlanIdAndIsCurrentTrue(
                        plan.getPlanId()
                );

        SubscriptionPlanVersion version =
                currentVersion.orElse(null);

        int totalFeatures = 0;
        int includedFeatures = 0;

        if (version != null) {
            totalFeatures = Math.toIntExact(
                    featureRepository.countByVersionVersionId(
                            version.getVersionId()
                    )
            );

            includedFeatures = Math.toIntExact(
                    featureRepository.countByVersionVersionIdAndIsIncludedTrue(
                            version.getVersionId()
                    )
            );
        }

        return AdminSubscriptionPlanDto.PlanSummary.builder()
                .id(plan.getPlanId())
                .name(plan.getPlanName())
                .slug(plan.getPlanSlug())
                .description(plan.getDescription())
                .isActive(plan.getIsActive())
                .isCustom(false)
                .isDefaultPlan(plan.getIsDefaultPlan())
                .currentVersionId(
                        version != null
                                ? version.getVersionId()
                                : null
                )
                .currentVersionNumber(
                        version != null
                                ? version.getVersionNumber()
                                : null
                )
                .priceMonthly(
                        version != null
                                ? version.getPriceMonthly()
                                : null
                )
                .priceAnnual(
                        version != null
                                ? version.getPriceAnnually()
                                : null
                )
                .priceQuarterly(version != null ? version.getPriceQuarterly() : null)
                .availableBillingCycles(version != null ? BillingCyclePricing.availableCycles(version) : Collections.emptyList())
                .trialDays(
                        version != null
                                ? version.getTrialDays()
                                : null
                )
                .gracePeriodDays(
                        version != null
                                ? version.getGracePeriodDays()
                                : null
                )
                .totalFeatures(totalFeatures)
                .includedFeatures(includedFeatures)
                .createdAt(plan.getCreatedAt())
                .updatedAt(plan.getUpdatedAt())
                .build();
    }

    private AdminSubscriptionPlanDto.PlanDetail convertToPlanDetail(
            SubscriptionPlan plan
    ) {
        Optional<SubscriptionPlanVersion> currentVersion =
                versionRepository.findByPlanPlanIdAndIsCurrentTrue(
                        plan.getPlanId()
                );

        SubscriptionPlanVersion version =
                currentVersion.orElse(null);

        List<AdminSubscriptionPlanDto.FeatureInfo> features =
                version == null
                        ? Collections.emptyList()
                        : featureRepository
                                .findByVersionVersionId(
                                        version.getVersionId()
                                )
                                .stream()
                                .map(this::convertToFeatureInfo)
                                .collect(Collectors.toList());

        return AdminSubscriptionPlanDto.PlanDetail.builder()
                .id(plan.getPlanId())
                .name(plan.getPlanName())
                .slug(plan.getPlanSlug())
                .description(plan.getDescription())
                .isActive(plan.getIsActive())
                .isCustom(false)
                .isDefaultPlan(plan.getIsDefaultPlan())
                .currentVersionId(
                        version != null
                                ? version.getVersionId()
                                : null
                )
                .currentVersionNumber(
                        version != null
                                ? version.getVersionNumber()
                                : null
                )
                .priceMonthly(
                        version != null
                                ? version.getPriceMonthly()
                                : null
                )
                .priceAnnual(
                        version != null
                                ? version.getPriceAnnually()
                                : null
                )
                .priceQuarterly(version != null ? version.getPriceQuarterly() : null)
                .availableBillingCycles(version != null ? BillingCyclePricing.availableCycles(version) : Collections.emptyList())
                .trialDays(
                        version != null
                                ? version.getTrialDays()
                                : null
                )
                .gracePeriodDays(
                        version != null
                                ? version.getGracePeriodDays()
                                : null
                )
                .versionLocked(
                        version != null &&
                                Boolean.TRUE.equals(
                                        version.getIsLocked()
                                )
                )
                .features(features)
                .createdAt(plan.getCreatedAt())
                .updatedAt(plan.getUpdatedAt())
                .createdByName("System")
                .updatedByName("System")
                .build();
    }

    private AdminSubscriptionPlanDto.PlanVersionSummary convertToVersionSummary(
            SubscriptionPlanVersion version
    ) {
        int totalFeatures = Math.toIntExact(
                featureRepository.countByVersionVersionId(
                        version.getVersionId()
                )
        );

        int includedFeatures = Math.toIntExact(
                featureRepository.countByVersionVersionIdAndIsIncludedTrue(
                        version.getVersionId()
                )
        );

        return AdminSubscriptionPlanDto.PlanVersionSummary.builder()
                .versionId(version.getVersionId())
                .planId(version.getPlan().getPlanId())
                .planName(version.getPlan().getPlanName())
                .versionNumber(version.getVersionNumber())
                .priceMonthly(version.getPriceMonthly())
                .priceQuarterly(version.getPriceQuarterly())
                .priceAnnual(version.getPriceAnnually())
                .availableBillingCycles(BillingCyclePricing.availableCycles(version))
                .trialDays(version.getTrialDays())
                .gracePeriodDays(version.getGracePeriodDays())
                .isCurrent(version.getIsCurrent())
                .isLocked(version.getIsLocked())
                .totalFeatures(totalFeatures)
                .includedFeatures(includedFeatures)
                .createdAt(version.getCreatedAt())
                .build();
    }

    private AdminSubscriptionPlanDto.PlanVersionDetail convertToVersionDetail(
            SubscriptionPlanVersion version
    ) {
        List<AdminSubscriptionPlanDto.FeatureInfo> features =
                featureRepository
                        .findByVersionVersionId(
                                version.getVersionId()
                        )
                        .stream()
                        .map(this::convertToFeatureInfo)
                        .collect(Collectors.toList());

        return AdminSubscriptionPlanDto.PlanVersionDetail.builder()
                .versionId(version.getVersionId())
                .planId(version.getPlan().getPlanId())
                .planName(version.getPlan().getPlanName())
                .versionNumber(version.getVersionNumber())
                .priceMonthly(version.getPriceMonthly())
                .priceQuarterly(version.getPriceQuarterly())
                .priceAnnual(version.getPriceAnnually())
                .availableBillingCycles(BillingCyclePricing.availableCycles(version))
                .trialDays(version.getTrialDays())
                .gracePeriodDays(version.getGracePeriodDays())
                .isCurrent(version.getIsCurrent())
                .isLocked(version.getIsLocked())
                .features(features)
                .createdAt(version.getCreatedAt())
                .updatedAt(null)
                .build();
    }

    private AdminSubscriptionPlanDto.FeatureInfo convertToFeatureInfo(
            SubscriptionVersionFeature feature
    ) {
        FeatureMaster featureMaster = feature.getFeatureMaster();
        if (featureMaster == null && feature.getFeatureCode() != null) {
            // Older database rows may have a missing feature_master_id while
            // retaining the feature snapshot. Recover the link by its unique code.
            featureMaster = featureMasterService.getFeatureByCodeWithNull(feature.getFeatureCode());
        }

        if (featureMaster == null) {
            log.warn(
                    "Subscription version feature {} ({}) has no matching feature master; returning snapshot without master ID",
                    feature.getFeatureId(),
                    feature.getFeatureCode()
            );
        }

        return AdminSubscriptionPlanDto.FeatureInfo.builder()
                .id(feature.getFeatureId())
                .featureMasterId(
                        featureMaster != null
                                ? featureMaster.getFeatureMasterId()
                                : null
                )
                .featureCode(feature.getFeatureCode())
                .featureName(feature.getFeatureName())
                .description(feature.getFeatureDescription())
                .valueType(feature.getValueType())
                .isIncluded(feature.getIsIncluded())
                .limitValue(feature.getLimitValue())
                .build();
    }

    private List<SubscriptionPlan> applySorting(
            List<SubscriptionPlan> plans,
            String sortBy,
            String sortDirection
    ) {
        String field =
                sortBy == null || sortBy.isBlank()
                        ? "createdAt"
                        : sortBy.toLowerCase();

        String direction =
                sortDirection == null || sortDirection.isBlank()
                        ? "DESC"
                        : sortDirection.toUpperCase();

        Comparator<SubscriptionPlan> comparator =
                switch (field) {
                    case "planname", "name" ->
                            Comparator.comparing(
                                    SubscriptionPlan::getPlanName,
                                    Comparator.nullsLast(String::compareToIgnoreCase)
                            );

                    case "planslug", "slug" ->
                            Comparator.comparing(
                                    SubscriptionPlan::getPlanSlug,
                                    Comparator.nullsLast(String::compareToIgnoreCase)
                            );

                    case "active", "isactive" ->
                            Comparator.comparing(
                                    SubscriptionPlan::getIsActive
                            );

                    default ->
                            Comparator.comparing(
                                    SubscriptionPlan::getCreatedAt
                            );
                };

        if ("DESC".equals(direction)) {
            comparator = comparator.reversed();
        }

        return plans.stream()
                .sorted(comparator)
                .collect(Collectors.toList());
    }

    private List<SubscriptionPlanVersion> applyVersionSorting(
            List<SubscriptionPlanVersion> versions,
            String sortBy,
            String sortDirection
    ) {
        String field =
                sortBy == null || sortBy.isBlank()
                        ? "versionNumber"
                        : sortBy.toLowerCase();

        String direction =
                sortDirection == null || sortDirection.isBlank()
                        ? "DESC"
                        : sortDirection.toUpperCase();

        Comparator<SubscriptionPlanVersion> comparator =
                switch (field) {
                    case "price", "pricemonthly" ->
                            Comparator.comparing(
                                    SubscriptionPlanVersion::getPriceMonthly
                            );

                    case "createdat" ->
                            Comparator.comparing(
                                    SubscriptionPlanVersion::getCreatedAt
                            );

                    default ->
                            Comparator.comparing(
                                    SubscriptionPlanVersion::getVersionNumber
                            );
                };

        if ("DESC".equals(direction)) {
            comparator = comparator.reversed();
        }

        return versions.stream()
                .sorted(comparator)
                .collect(Collectors.toList());
    }

    private void validateCreatePlanRequest(
            AdminSubscriptionPlanDto.CreatePlanRequest request
    ) {
        if (request == null) {
            throw new ValidationException(
                    Map.of("request", "Request body is required")
            );
        }

        Map<String, String> errors = new HashMap<>();

        if (request.getName() == null ||
                request.getName().isBlank()) {
            errors.put("name", "Plan name is required");
        }

        if (request.getSlug() == null ||
                request.getSlug().isBlank()) {
            errors.put("slug", "Plan slug is required");
        } else if (!request.getSlug().matches(
                "^[a-z0-9-]+$"
        )) {
            errors.put(
                    "slug",
                    "Plan slug must contain only lowercase letters, numbers, and hyphens"
            );
        }

        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }

    private void validateCreateVersionRequest(
            AdminSubscriptionPlanDto.CreatePlanVersionRequest request
    ) {
        if (request == null) {
            throw new ValidationException(
                    Map.of("request", "Version request is required")
            );
        }

        Map<String, String> errors = new HashMap<>();

        if (request.getPriceMonthly() == null) {
            errors.put(
                    "priceMonthly",
                    "Monthly price is required"
            );
        } else if (
                request.getPriceMonthly()
                        .compareTo(BigDecimal.ZERO) < 0
        ) {
            errors.put(
                    "priceMonthly",
                    "Monthly price cannot be negative"
            );
        }

        if (request.getPriceAnnual() != null &&
                request.getPriceAnnual()
                        .compareTo(BigDecimal.ZERO) < 0) {
            errors.put(
                    "priceAnnual",
                    "Annual price cannot be negative"
            );
        }
        if (request.getPriceQuarterly() != null &&
                request.getPriceQuarterly().compareTo(BigDecimal.ZERO) < 0) {
            errors.put("priceQuarterly", "Quarterly price cannot be negative");
        }

        if (request.getTrialDays() != null &&
                request.getTrialDays() < 0) {
            errors.put(
                    "trialDays",
                    "Trial days cannot be negative"
            );
        }

        if (request.getGracePeriodDays() != null &&
                request.getGracePeriodDays() < 0) {
            errors.put(
                    "gracePeriodDays",
                    "Grace period cannot be negative"
            );
        }

        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }

    private void validateUpdateVersionRequest(
            AdminSubscriptionPlanDto.UpdatePlanVersionRequest request
    ) {
        if (request == null) {
            throw new ValidationException(
                    Map.of("request", "Version request is required")
            );
        }

        Map<String, String> errors = new HashMap<>();

        if (request.getPriceMonthly() == null) {
            errors.put(
                    "priceMonthly",
                    "Monthly price is required"
            );
        }

        if (request.getPriceMonthly() != null &&
                request.getPriceMonthly()
                        .compareTo(BigDecimal.ZERO) < 0) {
            errors.put(
                    "priceMonthly",
                    "Monthly price cannot be negative"
            );
        }

        if (request.getPriceAnnual() != null &&
                request.getPriceAnnual()
                        .compareTo(BigDecimal.ZERO) < 0) {
            errors.put(
                    "priceAnnual",
                    "Annual price cannot be negative"
            );
        }
        if (request.getPriceQuarterly() != null &&
                request.getPriceQuarterly().compareTo(BigDecimal.ZERO) < 0) {
            errors.put("priceQuarterly", "Quarterly price cannot be negative");
        }

        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }

    private void validateFeatureRequest(
            AdminSubscriptionPlanDto.FeatureRequest request
    ) {
        Map<String, String> errors = new HashMap<>();

        if (request.getFeatureCode() == null ||
                request.getFeatureCode().isBlank()) {
            errors.put(
                    "featureCode",
                    "Feature code is required"
            );
        }

        if (request.getFeatureName() == null ||
                request.getFeatureName().isBlank()) {
            errors.put(
                    "featureName",
                    "Feature name is required"
            );
        }

        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }

    private void validateFeatureValue(
            SubscriptionVersionFeature feature
    ) {
        if (feature.getValueType() == FeatureValueType.LIMIT &&
                feature.getLimitValue() != null &&
                feature.getLimitValue() < 0) {

            throw new ValidationException(
                    Map.of(
                            feature.getFeatureCode(),
                            "Feature limit cannot be negative"
                    )
            );
        }

        if (feature.getValueType() == FeatureValueType.BOOLEAN) {
            feature.setLimitValue(null);
        }
    }

    private BigDecimal calculateAverageMonthlyPrice() {
        List<SubscriptionPlanVersion> versions =
                versionRepository.findAll();

        List<BigDecimal> prices =
                versions.stream()
                        .filter(v ->
                                Boolean.TRUE.equals(
                                        v.getIsCurrent()
                                )
                        )
                        .map(SubscriptionPlanVersion::getPriceMonthly)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toList());

        if (prices.isEmpty()) {
            return BigDecimal.ZERO;
        }

        BigDecimal total =
                prices.stream()
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

        return total.divide(
                BigDecimal.valueOf(prices.size()),
                2,
                java.math.RoundingMode.HALF_UP
        );
    }

    public  SubscriptionPlan getDefaultSubscriptionPlan(){
        return planRepository.findByIsDefaultPlanTrue()
                .orElseThrow(() -> new NotFoundException("No default subscription plan configured"));
    }

    public List<SubscriptionPlan> getActiveSubscriptionPlans(){
        return planRepository.findByIsActive(true);
    }
}
