package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.AdminSubscriptionPlanDto;
import com.krunity.HostelManagment.service.AdminSubscriptionPlanService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/admin/subscription-plans")
@Slf4j
@PreAuthorize("hasRole('ADMIN')")
public class AdminSubscriptionPlanController {

    private final AdminSubscriptionPlanService planService;

    public AdminSubscriptionPlanController(AdminSubscriptionPlanService planService) {
        this.planService = planService;
    }

    @PostMapping("/create")
    public ResponseEntity<Map<String, Object>> createPlan(
            @RequestBody AdminSubscriptionPlanDto.CreatePlanRequest request,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader
    ) {
        log.info("Create subscription plan request - name: {}, slug: {}",
                request.getName(), request.getSlug());

        String token = authHeader.replace("Bearer ", "");

        AdminSubscriptionPlanDto.ActionResponse response =
                planService.createPlan(request, token);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", response.getSuccess());
        result.put("message", response.getMessage());
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    @GetMapping("/list")
    public ResponseEntity<Map<String, Object>> listPlans(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(required = false) Boolean isCustom,
            @RequestParam(defaultValue = "0") Integer pageNumber,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader
    ) {
        log.info("List subscription plans request - search: {}, active: {}, page: {}",
                search, isActive, pageNumber);

        String token = authHeader.replace("Bearer ", "");

        AdminSubscriptionPlanDto.PlanFilter filter =
                AdminSubscriptionPlanDto.PlanFilter.builder()
                        .search(search)
                        .isActive(isActive)
                        .isCustom(isCustom)
                        .pageNumber(pageNumber)
                        .pageSize(pageSize)
                        .sortBy(sortBy)
                        .sortDirection(sortDirection)
                        .build();

        AdminSubscriptionPlanDto.PlanListResponse response =
                planService.listPlans(filter, token);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    @GetMapping("/statistics")
    public ResponseEntity<Map<String, Object>> getPlanStatistics(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader
    ) {
        log.info("Get subscription plan statistics request");

        String token = authHeader.replace("Bearer ", "");

        AdminSubscriptionPlanDto.PlanStatisticsResponse response =
                planService.getPlanStatistics(token);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    @GetMapping("/{planId}")
    public ResponseEntity<Map<String, Object>> getPlanDetail(
            @PathVariable UUID planId,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader
    ) {
        log.info("Get subscription plan detail request - planId: {}", planId);

        AdminSubscriptionPlanDto.PlanDetail response =
                planService.getPlanDetail(planId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    @PutMapping("/{planId}")
    public ResponseEntity<Map<String, Object>> updatePlan(
            @PathVariable UUID planId,
            @RequestBody AdminSubscriptionPlanDto.UpdatePlanRequest request,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader
    ) {
        log.info("Update subscription plan request - planId: {}", planId);

        String token = authHeader.replace("Bearer ", "");

        AdminSubscriptionPlanDto.ActionResponse response =
                planService.updatePlan(planId, request, token);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", response.getSuccess());
        result.put("message", response.getMessage());
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    @DeleteMapping("/{planId}")
    public ResponseEntity<Map<String, Object>> deletePlan(
            @PathVariable UUID planId,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader
    ) {
        log.info("Delete subscription plan request - planId: {}", planId);

        String token = authHeader.replace("Bearer ", "");

        AdminSubscriptionPlanDto.ActionResponse response =
                planService.deletePlan(planId, token);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", response.getSuccess());
        result.put("message", response.getMessage());
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    @PostMapping("/{planId}/activate")
    public ResponseEntity<Map<String, Object>> activatePlan(
            @PathVariable UUID planId,
            @RequestBody(required = false)
            AdminSubscriptionPlanDto.ActivationRequest request,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader
    ) {
        log.info("Activate subscription plan request - planId: {}", planId);

        String token = authHeader.replace("Bearer ", "");


        request = AdminSubscriptionPlanDto.ActivationRequest.builder()
                    .isActive(true)
                    .build();

        AdminSubscriptionPlanDto.ActionResponse response =
                planService.togglePlanStatus(planId, request, token);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", response.getSuccess());
        result.put("message", response.getMessage());
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    @PostMapping("/{planId}/deactivate")
    public ResponseEntity<Map<String, Object>> deactivatePlan(
            @PathVariable UUID planId,
            @RequestBody(required = false)
            AdminSubscriptionPlanDto.ActivationRequest request,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader
    ) {
        log.info("Deactivate subscription plan request - planId: {}", planId);

        String token = authHeader.replace("Bearer ", "");


        request = AdminSubscriptionPlanDto.ActivationRequest.builder()
                    .isActive(false)
                    .build();


        AdminSubscriptionPlanDto.ActionResponse response =
                planService.togglePlanStatus(planId, request ,token);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", response.getSuccess());
        result.put("message", response.getMessage());
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    @PostMapping("/{planId}/versions")
    public ResponseEntity<Map<String, Object>> createPlanVersion(
            @PathVariable UUID planId,
            @RequestBody AdminSubscriptionPlanDto.CreatePlanVersionRequest request,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader
    ) {
        log.info("Create subscription plan version request - planId: {}", planId);

        String token = authHeader.replace("Bearer ", "");

        AdminSubscriptionPlanDto.ActionResponse response =
                planService.createPlanVersion(planId, request, token);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", response.getSuccess());
        result.put("message", response.getMessage());
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    @GetMapping("/{planId}/versions")
    public ResponseEntity<Map<String, Object>> listPlanVersions(
            @PathVariable UUID planId,
            @RequestParam(defaultValue = "0") Integer pageNumber,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(defaultValue = "versionNumber") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader
    ) {
        log.info("List subscription plan versions - planId: {}", planId);

        String token = authHeader.replace("Bearer ", "");

        AdminSubscriptionPlanDto.PlanVersionListResponse response =
                planService.listPlanVersions(
                        planId,
                        pageNumber,
                        pageSize,
                        sortBy,
                        sortDirection,
                        token
                );

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    @GetMapping("/{planId}/versions/{versionId}")
    public ResponseEntity<Map<String, Object>> getPlanVersion(
            @PathVariable UUID planId,
            @PathVariable UUID versionId,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader
    ) {
        log.info(
                "Get subscription plan version - planId: {}, versionId: {}",
                planId,
                versionId
        );

        AdminSubscriptionPlanDto.PlanVersionDetail response =
                planService.getPlanVersion(planId, versionId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    @PutMapping("/{planId}/versions/{versionId}")
    public ResponseEntity<Map<String, Object>> updatePlanVersion(
            @PathVariable UUID planId,
            @PathVariable UUID versionId,
            @RequestBody AdminSubscriptionPlanDto.UpdatePlanVersionRequest request,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader
    ) {
        log.info(
                "Update subscription plan version - planId: {}, versionId: {}",
                planId,
                versionId
        );

        String token = authHeader.replace("Bearer ", "");

        AdminSubscriptionPlanDto.ActionResponse response =
                planService.updatePlanVersion(
                        planId,
                        versionId,
                        request,
                        token
                );

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", response.getSuccess());
        result.put("message", response.getMessage());
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    @DeleteMapping("/{planId}/versions/{versionId}")
    public ResponseEntity<Map<String, Object>> deletePlanVersion(
            @PathVariable UUID planId,
            @PathVariable UUID versionId,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader
    ) {
        log.info(
                "Delete subscription plan version - planId: {}, versionId: {}",
                planId,
                versionId
        );

        String token = authHeader.replace("Bearer ", "");

        AdminSubscriptionPlanDto.ActionResponse response =
                planService.deletePlanVersion(
                        planId,
                        versionId,
                        token
                );

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", response.getSuccess());
        result.put("message", response.getMessage());
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }

    @PostMapping("/{planId}/versions/set-current")
    public ResponseEntity<Map<String, Object>> setCurrentVersion(
            @PathVariable UUID planId,
            @RequestBody AdminSubscriptionPlanDto.SetCurrentVersionRequest request,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader
    ) {
        log.info(
                "Set current subscription plan version - planId: {}, versionId: {}",
                planId,
                request.getVersionId()
        );

        String token = authHeader.replace("Bearer ", "");

        AdminSubscriptionPlanDto.ActionResponse response =
                planService.setCurrentVersion(planId, request, token);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", response.getSuccess());
        result.put("message", response.getMessage());
        result.put("data", response);
        result.put("timestamp", LocalDateTime.now());

        return ResponseEntity.ok(result);
    }
}
