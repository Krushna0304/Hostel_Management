package com.krunity.HostelManagment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/** Contracts for the platform operations and maintenance workspace. */
public final class SystemManagementDto {
    private SystemManagementDto() {
    }

    public record Overview(
            String applicationName,
            String applicationStatus,
            DatabaseStatus database,
            PlatformMetrics metrics,
            MaintenanceSettings maintenance,
            LocalDateTime serverTime,
            long uptimeSeconds
    ) {
    }

    public record DatabaseStatus(String status, String productName, String productVersion) {
    }

    public record PlatformMetrics(long owners, long tenants, long hostels, long activeSubscriptions) {
    }

    public record MaintenanceSettings(boolean enabled, String message, LocalDateTime updatedAt, String updatedBy) {
    }

    public record UpdateMaintenanceRequest(
            @NotNull Boolean enabled,
            @Size(max = 500) String message
    ) {
    }

    public record MaintenanceAuditEntry(boolean enabled, String message, String changedBy, LocalDateTime createdAt) {
    }

    public record MaintenanceHistory(List<MaintenanceAuditEntry> entries) {
    }
}
