package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.FeatureMasterDto;
import com.krunity.HostelManagment.dto.FeatureStatistics;
import com.krunity.HostelManagment.model.FeatureMaster;
import com.krunity.HostelManagment.service.FeatureMasterService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/admin/features")
@Slf4j
@PreAuthorize("hasRole('ADMIN')")
public class AdminFeatureMasterController {

    private final FeatureMasterService featureMasterService;

    public AdminFeatureMasterController(FeatureMasterService featureMasterService) {
        this.featureMasterService = featureMasterService;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> createFeature(
            @RequestBody FeatureMasterDto.CreateFeatureRequest request
    ) {
        log.info("Create feature request - featureCode: {}", request.getFeatureCode());

        FeatureMaster feature = featureMasterService.createFeature(
                request.getFeatureCode(),
                request.getFeatureName(),
                request.getFeatureDescription(),
                request.getValueType()
        );

        FeatureMasterDto.FeatureCreateResponse response = FeatureMasterDto.FeatureCreateResponse.builder()
                .featureMasterId(feature.getFeatureMasterId())
                .featureCode(feature.getFeatureCode())
                .featureName(feature.getFeatureName())
                .isActive(feature.getIsActive())
                .createdAt(feature.getCreatedAt())
                .message("Feature created successfully")
                .build();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @GetMapping("/{featureMasterId}")
    public ResponseEntity<Map<String, Object>> getFeature(
            @PathVariable UUID featureMasterId
    ) {
        log.info("Get feature request - featureMasterId: {}", featureMasterId);

        FeatureMaster feature = featureMasterService.getFeatureById(featureMasterId);

        FeatureMasterDto.FeatureResponse response = FeatureMasterDto.FeatureResponse.builder()
                .featureMasterId(feature.getFeatureMasterId())
                .featureCode(feature.getFeatureCode())
                .featureName(feature.getFeatureName())
                .featureDescription(feature.getFeatureDescription())
                .valueType(feature.getValueType())
                .isActive(feature.getIsActive())
                .createdAt(feature.getCreatedAt())
                .updatedAt(feature.getUpdatedAt())
                .build();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    @GetMapping("/list")
    public ResponseEntity<Map<String, Object>> listFeatures(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort
    ) {
        log.info("List features request - page: {}, size: {}, sort: {}", page, size, sort);

        String[] sortParts = sort.split(",");
        Sort.Direction direction = sortParts.length > 1 && "asc".equalsIgnoreCase(sortParts[1])
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;
        String sortBy = sortParts[0];

        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));
        Page<FeatureMaster> featurePage = featureMasterService.getAllFeatures(pageable);

        List<FeatureMasterDto.FeatureListItem> features = featurePage.getContent().stream()
                .map(f -> FeatureMasterDto.FeatureListItem.builder()
                        .featureMasterId(f.getFeatureMasterId())
                        .featureCode(f.getFeatureCode())
                        .featureName(f.getFeatureName())
                        .featureDescription(f.getFeatureDescription())
                        .valueType(f.getValueType())
                        .isActive(f.getIsActive())
                        .createdAt(f.getCreatedAt())
                        .build())
                .collect(Collectors.toList());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", features);
        result.put("pagination", Map.of(
                "totalElements", featurePage.getTotalElements(),
                "totalPages", featurePage.getTotalPages(),
                "currentPage", page,
                "pageSize", size,
                "hasNextPage", featurePage.hasNext(),
                "hasPreviousPage", featurePage.hasPrevious()
        ));
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    @GetMapping("/active")
    public ResponseEntity<Map<String, Object>> getActiveFeatures(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        log.info("Get active features request - page: {}, size: {}", page, size);

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<FeatureMaster> featurePage = featureMasterService.getActiveFeatures(pageable);

        List<FeatureMasterDto.FeatureListItem> features = featurePage.getContent().stream()
                .map(f -> FeatureMasterDto.FeatureListItem.builder()
                        .featureMasterId(f.getFeatureMasterId())
                        .featureCode(f.getFeatureCode())
                        .featureName(f.getFeatureName())
                        .featureDescription(f.getFeatureDescription())
                        .valueType(f.getValueType())
                        .isActive(f.getIsActive())
                        .createdAt(f.getCreatedAt())
                        .build())
                .collect(Collectors.toList());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", features);
        result.put("pagination", Map.of(
                "totalElements", featurePage.getTotalElements(),
                "totalPages", featurePage.getTotalPages(),
                "currentPage", page,
                "pageSize", size
        ));
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    @GetMapping("/search")
    public ResponseEntity<Map<String, Object>> searchFeatures(
            @RequestParam String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        log.info("Search features request - search: {}, page: {}, size: {}", search, page, size);

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<FeatureMaster> featurePage = featureMasterService.searchFeatures(search, pageable);

        List<FeatureMasterDto.FeatureListItem> features = featurePage.getContent().stream()
                .map(f -> FeatureMasterDto.FeatureListItem.builder()
                        .featureMasterId(f.getFeatureMasterId())
                        .featureCode(f.getFeatureCode())
                        .featureName(f.getFeatureName())
                        .featureDescription(f.getFeatureDescription())
                        .valueType(f.getValueType())
                        .isActive(f.getIsActive())
                        .createdAt(f.getCreatedAt())
                        .build())
                .collect(Collectors.toList());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", features);
        result.put("pagination", Map.of(
                "totalElements", featurePage.getTotalElements(),
                "totalPages", featurePage.getTotalPages(),
                "currentPage", page,
                "pageSize", size,
                "hasNextPage", featurePage.hasNext(),
                "hasPreviousPage", featurePage.hasPrevious()
        ));
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    @GetMapping("/statistics")
    public ResponseEntity<Map<String, Object>> getStatistics() {
        log.info("Get feature statistics request");

        FeatureStatistics stats = featureMasterService.getFeatureStatistics();

        FeatureMasterDto.FeatureStatisticsResponse response = FeatureMasterDto.FeatureStatisticsResponse.builder()
                .totalFeatures(stats.getTotalFeatures())
                .activeFeatures(stats.getActiveFeatures())
                .inactiveFeatures(stats.getInactiveFeatures())
                .build();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    // ==================== UPDATE ENDPOINTS ====================
    @PutMapping("/{featureMasterId}")
    public ResponseEntity<Map<String, Object>> updateFeature(
            @PathVariable UUID featureMasterId,
            @RequestBody FeatureMasterDto.UpdateFeatureRequest request
    ) {
        log.info("Update feature request - featureMasterId: {}", featureMasterId);

        FeatureMaster feature = featureMasterService.updateFeature(
                featureMasterId,
                request.getFeatureName(),
                request.getFeatureDescription(),
                request.getValueType()
        );

        FeatureMasterDto.FeatureUpdateResponse response = FeatureMasterDto.FeatureUpdateResponse.builder()
                .featureMasterId(feature.getFeatureMasterId())
                .featureCode(feature.getFeatureCode())
                .featureName(feature.getFeatureName())
                .updatedAt(feature.getUpdatedAt())
                .message("Feature updated successfully")
                .build();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    // ==================== ACTIVATION/DEACTIVATION ENDPOINTS ====================
    @PatchMapping("/{featureMasterId}/activate")
    public ResponseEntity<Map<String, Object>> activateFeature(
            @PathVariable UUID featureMasterId
    ) {
        log.info("Activate feature request - featureMasterId: {}", featureMasterId);

        FeatureMaster feature = featureMasterService.activateFeature(featureMasterId);

        FeatureMasterDto.FeatureStatusResponse response = FeatureMasterDto.FeatureStatusResponse.builder()
                .featureMasterId(feature.getFeatureMasterId())
                .featureCode(feature.getFeatureCode())
                .isActive(feature.getIsActive())
                .updatedAt(feature.getUpdatedAt())
                .message("Feature activated successfully")
                .build();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    /**
     * Deactivate a feature
     * PATCH /admin/features/{featureMasterId}/deactivate
     * @param featureMasterId the feature ID
     * @return deactivation response
     */
    @PatchMapping("/{featureMasterId}/deactivate")
    public ResponseEntity<Map<String, Object>> deactivateFeature(
            @PathVariable UUID featureMasterId
    ) {
        log.info("Deactivate feature request - featureMasterId: {}", featureMasterId);

        FeatureMaster feature = featureMasterService.deactivateFeature(featureMasterId);

        FeatureMasterDto.FeatureStatusResponse response = FeatureMasterDto.FeatureStatusResponse.builder()
                .featureMasterId(feature.getFeatureMasterId())
                .featureCode(feature.getFeatureCode())
                .isActive(feature.getIsActive())
                .updatedAt(feature.getUpdatedAt())
                .message("Feature deactivated successfully")
                .build();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    /**
     * Toggle feature status (active/inactive)
     * PATCH /admin/features/{featureMasterId}/toggle
     * @param featureMasterId the feature ID
     * @return toggle response
     */
    @PatchMapping("/{featureMasterId}/toggle")
    public ResponseEntity<Map<String, Object>> toggleFeatureStatus(
            @PathVariable UUID featureMasterId
    ) {
        log.info("Toggle feature status request - featureMasterId: {}", featureMasterId);

        FeatureMaster feature = featureMasterService.toggleFeatureStatus(featureMasterId);

        FeatureMasterDto.FeatureStatusResponse response = FeatureMasterDto.FeatureStatusResponse.builder()
                .featureMasterId(feature.getFeatureMasterId())
                .featureCode(feature.getFeatureCode())
                .isActive(feature.getIsActive())
                .updatedAt(feature.getUpdatedAt())
                .message("Feature status toggled successfully. New status: " + (feature.getIsActive() ? "ACTIVE" : "INACTIVE"))
                .build();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    // ==================== DELETE ENDPOINTS ====================

    /**
     * Delete a feature master record
     * DELETE /admin/features/{featureMasterId}
     * @param featureMasterId the feature ID
     * @return deletion response
     */
    @DeleteMapping("/{featureMasterId}")
    public ResponseEntity<Map<String, Object>> deleteFeature(
            @PathVariable UUID featureMasterId
    ) {
        log.info("Delete feature request - featureMasterId: {}", featureMasterId);

        featureMasterService.deleteFeature(featureMasterId);

        FeatureMasterDto.FeatureDeleteResponse response = FeatureMasterDto.FeatureDeleteResponse.builder()
                .featureMasterId(featureMasterId)
                .deletedAt(LocalDateTime.now())
                .message("Feature deleted successfully")
                .build();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    // ==================== HEALTH CHECK ====================

    /**
     * Health check endpoint
     * GET /admin/features/health
     * @return health status
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        log.info("Feature master controller health check");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("status", "HEALTHY");
        result.put("service", "AdminFeatureMasterController");
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }
}
