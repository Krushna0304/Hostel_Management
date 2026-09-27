package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.AdminHostelDto.*;
import com.krunity.HostelManagment.service.AdminHostelService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Admin Hostel Management Controller
 * Handles hostel list, filtering, details, approval, suspension, and reactivation
 */
@RestController
@RequestMapping("/admin/hostels")
@CrossOrigin(origins = "${app.cors.allowed-origins}", allowCredentials = "true")
@Slf4j
public class AdminHostelController {

    private final AdminHostelService adminHostelService;

    public AdminHostelController(AdminHostelService adminHostelService) {
        this.adminHostelService = adminHostelService;
    }

    /**
     * Get list of all hostels with filtering and pagination
     * GET /admin/hostels/list?search=&status=ACTIVE&page=0&size=10&sortBy=created_at&sortDir=DESC
     */
    @GetMapping("/list")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> listHostels(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) UUID ownerId,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(defaultValue = "created_at") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {

        try {
            HostelFilter filter = HostelFilter.builder()
                    .search(search)
                    .status(status)
                    .ownerId(ownerId)
                    .pageNumber(page)
                    .pageSize(size)
                    .sortBy(sortBy)
                    .sortDirection(sortDir)
                    .build();

            HostelListResponse response = adminHostelService.getAllHostels(filter);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("data", response);
            result.put("timestamp", java.time.LocalDateTime.now());

            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("Error listing hostels", e);
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", "Failed to list hostels");
            error.put("error", e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }

    /**
     * Get hostels by status (ACTIVE, SUSPENDED, PENDING_APPROVAL)
     * GET /admin/hostels/status/ACTIVE?page=0&size=10
     */
    @GetMapping("/status/{status}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getHostelsByStatus(
            @PathVariable String status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(defaultValue = "created_at") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {

        try {
            HostelFilter filter = HostelFilter.builder()
                    .search(search)
                    .pageNumber(page)
                    .pageSize(size)
                    .sortBy(sortBy)
                    .sortDirection(sortDir)
                    .build();

            HostelListResponse response = adminHostelService.getHostelsByStatus(status, filter);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("data", response);
            result.put("timestamp", java.time.LocalDateTime.now());

            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("Error listing hostels by status", e);
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", "Failed to list hostels");
            error.put("error", e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }

    /**
     * Get hostel details by ID
     * GET /admin/hostels/{hostelId}
     */
    @GetMapping("/{hostelId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getHostelDetail(@PathVariable UUID hostelId) {
        try {
            HostelDetail hostelDetail = adminHostelService.getHostelDetail(hostelId);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("data", hostelDetail);
            result.put("timestamp", java.time.LocalDateTime.now());

            return ResponseEntity.ok(result);
        } catch (com.krunity.HostelManagment.exception.NotFoundException e) {
            log.warn("Hostel not found: {}", hostelId);
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", e.getMessage());
            return ResponseEntity.status(404).body(error);
        } catch (Exception e) {
            log.error("Error getting hostel detail", e);
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", "Failed to get hostel details");
            error.put("error", e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }

    /**
     * Approve a pending hostel
     * POST /admin/hostels/{hostelId}/approve
     */
    @PostMapping("/{hostelId}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> approveHostel(
            @PathVariable UUID hostelId,
            @RequestBody(required = false) Map<String, String> body) {

        try {
            String reason = body != null ? body.get("reason") : "Approved by admin";

            ApproveRequest request = ApproveRequest.builder()
                    .hostelId(hostelId)
                    .reason(reason)
                    .build();

            ActionResponse response = adminHostelService.approveHostel(request);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", response.isSuccess());
            result.put("message", response.getMessage());
            result.put("timestamp", response.getTimestamp());
            result.put("hostelId", response.getHostelId());
            result.put("newStatus", response.getNewStatus());

            return ResponseEntity.ok(result);
        } catch (com.krunity.HostelManagment.exception.NotFoundException e) {
            log.warn("Hostel not found: {}", hostelId);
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
            log.error("Error approving hostel", e);
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", "Failed to approve hostel");
            error.put("error", e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }

    /**
     * Suspend a hostel
     * POST /admin/hostels/{hostelId}/suspend
     */
    @PostMapping("/{hostelId}/suspend")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> suspendHostel(
            @PathVariable UUID hostelId,
            @RequestBody(required = false) Map<String, String> body) {

        try {
            String reason = body != null ? body.get("reason") : "Suspended by admin";

            SuspendRequest request = SuspendRequest.builder()
                    .hostelId(hostelId)
                    .reason(reason)
                    .build();

            ActionResponse response = adminHostelService.suspendHostel(request);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", response.isSuccess());
            result.put("message", response.getMessage());
            result.put("timestamp", response.getTimestamp());
            result.put("hostelId", response.getHostelId());
            result.put("newStatus", response.getNewStatus());

            return ResponseEntity.ok(result);
        } catch (com.krunity.HostelManagment.exception.NotFoundException e) {
            log.warn("Hostel not found: {}", hostelId);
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
            log.error("Error suspending hostel", e);
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", "Failed to suspend hostel");
            error.put("error", e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }

    /**
     * Reactivate a suspended hostel
     * POST /admin/hostels/{hostelId}/reactivate
     */
    @PostMapping("/{hostelId}/reactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> reactivateHostel(
            @PathVariable UUID hostelId,
            @RequestBody(required = false) Map<String, String> body) {

        try {
            String reason = body != null ? body.get("reason") : "Reactivated by admin";

            ReactivateRequest request = ReactivateRequest.builder()
                    .hostelId(hostelId)
                    .reason(reason)
                    .build();

            ActionResponse response = adminHostelService.reactivateHostel(request);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", response.isSuccess());
            result.put("message", response.getMessage());
            result.put("timestamp", response.getTimestamp());
            result.put("hostelId", response.getHostelId());
            result.put("newStatus", response.getNewStatus());

            return ResponseEntity.ok(result);
        } catch (com.krunity.HostelManagment.exception.NotFoundException e) {
            log.warn("Hostel not found: {}", hostelId);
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
            log.error("Error reactivating hostel", e);
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", "Failed to reactivate hostel");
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
        response.put("module", "ADMIN_HOSTELS");
        response.put("timestamp", java.time.LocalDateTime.now());
        return ResponseEntity.ok(response);
    }
}
