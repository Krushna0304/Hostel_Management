package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.SystemManagementDto;
import com.krunity.HostelManagment.service.SystemManagementService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Map;

/** Administrative platform operations endpoints. */
@RestController
@RequestMapping("/admin/system")
@PreAuthorize("hasRole('ADMIN')")
public class SystemManagementController {
    private final SystemManagementService systemManagementService;

    public SystemManagementController(SystemManagementService systemManagementService) {
        this.systemManagementService = systemManagementService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getOverview() {
        return ok(systemManagementService.getOverview());
    }

    @GetMapping("/maintenance")
    public ResponseEntity<Map<String, Object>> getMaintenance() {
        return ok(systemManagementService.getMaintenanceSettings());
    }

    @PutMapping("/maintenance")
    public ResponseEntity<Map<String, Object>> updateMaintenance(
            @RequestBody @Valid SystemManagementDto.UpdateMaintenanceRequest request
    ) {
        return ok(systemManagementService.updateMaintenance(request));
    }

    @GetMapping("/maintenance/history")
    public ResponseEntity<Map<String, Object>> getMaintenanceHistory() {
        return ok(systemManagementService.getMaintenanceHistory());
    }

    private ResponseEntity<Map<String, Object>> ok(Object data) {
        return ResponseEntity.ok(Map.of("success", true, "data", data, "timestamp", LocalDateTime.now()));
    }
}
