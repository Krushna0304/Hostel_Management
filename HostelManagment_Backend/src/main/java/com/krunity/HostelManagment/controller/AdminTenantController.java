package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.AdminTenantDto.ActionResponse;
import com.krunity.HostelManagment.dto.AdminTenantDto.TenantFilter;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.service.AdminTenantService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Admin-only tenant directory, allocation context, and account access controls. */
@RestController
@RequestMapping("/admin/tenants")
@CrossOrigin(origins = "${app.cors.allowed-origins}", allowCredentials = "true")
@Slf4j
public class AdminTenantController {

    private final AdminTenantService adminTenantService;

    public AdminTenantController(AdminTenantService adminTenantService) {
        this.adminTenantService = adminTenantService;
    }

    @GetMapping("/list")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> listTenants(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String accountStatus,
            @RequestParam(required = false) String association,
            @RequestParam(required = false) UUID ownerId,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        try {
            return ok(adminTenantService.getTenants(TenantFilter.builder()
                    .search(search)
                    .accountStatus(accountStatus)
                    .association(association)
                    .ownerId(ownerId)
                    .pageNumber(page)
                    .pageSize(size)
                    .build()));
        } catch (Exception exception) {
            return failure("Failed to list tenants", exception);
        }
    }

    @GetMapping("/owners")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> listOwnersWithCurrentTenants() {
        try {
            return ok(adminTenantService.getOwnersWithCurrentTenants());
        } catch (Exception exception) {
            return failure("Failed to load owner filter", exception);
        }
    }

    @GetMapping("/{tenantId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getTenant(@PathVariable UUID tenantId) {
        try {
            return ok(adminTenantService.getTenantDetail(tenantId));
        } catch (NotFoundException exception) {
            return notFound(exception.getMessage());
        } catch (Exception exception) {
            return failure("Failed to load tenant details", exception);
        }
    }

    @PostMapping("/{tenantId}/suspend")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> suspendTenant(@PathVariable UUID tenantId, @RequestBody(required = false) Map<String, String> body) {
        return updateStatus(tenantId, body, false);
    }

    @PostMapping("/{tenantId}/reactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> reactivateTenant(@PathVariable UUID tenantId, @RequestBody(required = false) Map<String, String> body) {
        return updateStatus(tenantId, body, true);
    }

    private ResponseEntity<?> updateStatus(UUID tenantId, Map<String, String> body, boolean active) {
        try {
            String reason = body == null ? null : body.get("reason");
            ActionResponse response = active
                    ? adminTenantService.reactivateTenant(tenantId, reason)
                    : adminTenantService.suspendTenant(tenantId, reason);
            return ResponseEntity.ok(Map.of(
                    "success", response.isSuccess(),
                    "message", response.getMessage(),
                    "timestamp", response.getTimestamp()));
        } catch (NotFoundException exception) {
            return notFound(exception.getMessage());
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", exception.getMessage()));
        } catch (Exception exception) {
            return failure("Failed to update tenant account", exception);
        }
    }

    private ResponseEntity<?> ok(Object data) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("data", data);
        response.put("timestamp", LocalDateTime.now());
        return ResponseEntity.ok(response);
    }

    private ResponseEntity<?> notFound(String message) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("success", false, "message", message));
    }

    private ResponseEntity<?> failure(String message, Exception exception) {
        log.error(message, exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("success", false, "message", message));
    }
}
