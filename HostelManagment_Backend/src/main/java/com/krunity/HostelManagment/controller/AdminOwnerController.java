package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.AdminOwnerDto.*;
import com.krunity.HostelManagment.service.AdminOwnerService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Admin Owner Management Controller
 * Handles owner list, filtering, details, and status management
 */
@RestController
@RequestMapping("/admin/owners")
@CrossOrigin(origins = "${app.cors.allowed-origins}", allowCredentials = "true")
@Slf4j
public class AdminOwnerController {

    private final AdminOwnerService adminOwnerService;

    public AdminOwnerController(AdminOwnerService adminOwnerService) {
        this.adminOwnerService = adminOwnerService;
    }

    /**
     * Get list of all owners with filtering and pagination
     * GET /admin/owners/list?search=&status=ACTIVE&tier=PRO&page=0&size=10&sortBy=name&sortDir=ASC
     */
    @GetMapping("/list")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> listOwners(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String tier,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(defaultValue = "created_at") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {

        try {
            OwnerFilter filter = OwnerFilter.builder()
                    .search(search)
                    .status(status)
                    .tier(tier != null ? com.krunity.HostelManagment.enums.SubscriptionTier.valueOf(tier.toUpperCase()) : null)
                    .pageNumber(page)
                    .pageSize(size)
                    .sortBy(sortBy)
                    .sortDirection(sortDir)
                    .build();

            OwnerListResponse response = adminOwnerService.getAllOwners(filter);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("data", response);
            result.put("timestamp", java.time.LocalDateTime.now());

            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("Error listing owners", e);
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", "Failed to list owners");
            error.put("error", e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }

    /**
     * Get owner details by ID
     * GET /admin/owners/{ownerId}
     */
    @GetMapping("/{ownerId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getOwnerDetail(@PathVariable UUID ownerId) {
        try {
            OwnerDetail ownerDetail = adminOwnerService.getOwnerDetail(ownerId);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("data", ownerDetail);
            result.put("timestamp", java.time.LocalDateTime.now());

            return ResponseEntity.ok(result);
        } catch (com.krunity.HostelManagment.exception.NotFoundException e) {
            log.warn("Owner not found: {}", ownerId);
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", e.getMessage());
            return ResponseEntity.status(404).body(error);
        } catch (Exception e) {
            log.error("Error getting owner detail", e);
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", "Failed to get owner details");
            error.put("error", e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }

    /**
     * Suspend owner account
     * POST /admin/owners/{ownerId}/suspend
     */
    @PostMapping("/{ownerId}/suspend")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> suspendOwner(
            @PathVariable UUID ownerId,
            @RequestBody(required = false) Map<String, String> body) {

        try {
            String reason = body != null ? body.get("reason") : "Suspended by admin";

            SuspendRequest request = SuspendRequest.builder()
                    .ownerId(ownerId)
                    .reason(reason)
                    .build();

            ActionResponse response = adminOwnerService.suspendOwner(request);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", response.isSuccess());
            result.put("message", response.getMessage());
            result.put("timestamp", response.getTimestamp());

            return ResponseEntity.ok(result);
        } catch (com.krunity.HostelManagment.exception.NotFoundException e) {
            log.warn("Owner not found: {}", ownerId);
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", e.getMessage());
            return ResponseEntity.status(404).body(error);
        } catch (com.krunity.HostelManagment.exception.UnauthorizedException e) {
            log.warn("Invalid operation: {}", e.getMessage());
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", e.getMessage());
            return ResponseEntity.status(400).body(error);
        } catch (Exception e) {
            log.error("Error suspending owner", e);
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", "Failed to suspend owner");
            error.put("error", e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }

    /**
     * Reactivate suspended owner
     * POST /admin/owners/{ownerId}/reactivate
     */
    @PostMapping("/{ownerId}/reactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> reactivateOwner(
            @PathVariable UUID ownerId,
            @RequestBody(required = false) Map<String, String> body) {

        try {
            String reason = body != null ? body.get("reason") : "Reactivated by admin";

            ReactivateRequest request = ReactivateRequest.builder()
                    .ownerId(ownerId)
                    .reason(reason)
                    .build();

            ActionResponse response = adminOwnerService.reactivateOwner(request);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", response.isSuccess());
            result.put("message", response.getMessage());
            result.put("timestamp", response.getTimestamp());

            return ResponseEntity.ok(result);
        } catch (com.krunity.HostelManagment.exception.NotFoundException e) {
            log.warn("Owner not found: {}", ownerId);
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", e.getMessage());
            return ResponseEntity.status(404).body(error);
        } catch (com.krunity.HostelManagment.exception.UnauthorizedException e) {
            log.warn("Invalid operation: {}", e.getMessage());
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", e.getMessage());
            return ResponseEntity.status(400).body(error);
        } catch (Exception e) {
            log.error("Error reactivating owner", e);
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", "Failed to reactivate owner");
            error.put("error", e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }

    /**
     * Health check
     */
    @GetMapping("/health")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> health() {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("status", "UP");
        response.put("module", "ADMIN_OWNERS");
        response.put("timestamp", java.time.LocalDateTime.now());
        return ResponseEntity.ok(response);
    }
}
