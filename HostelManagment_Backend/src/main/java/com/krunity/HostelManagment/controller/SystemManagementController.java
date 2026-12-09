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
    public ResponseEntity<SystemManagementDto.Overview> getOverview() {
        return ResponseEntity.ok(systemManagementService.getOverview());
    }

    @GetMapping("/maintenance")
    public ResponseEntity<SystemManagementDto.MaintenanceSettings> getMaintenance() {
        return ResponseEntity.ok(systemManagementService.getMaintenanceSettings());
    }

    @PutMapping("/maintenance")
    public ResponseEntity<SystemManagementDto.MaintenanceSettings> updateMaintenance(
            @RequestBody @Valid SystemManagementDto.UpdateMaintenanceRequest request) {
        return ResponseEntity.ok(systemManagementService.updateMaintenance(request));
    }

    @GetMapping("/maintenance/history")
    public ResponseEntity<SystemManagementDto.MaintenanceHistory> getMaintenanceHistory() {
        return ResponseEntity.ok(systemManagementService.getMaintenanceHistory());
    }
}
