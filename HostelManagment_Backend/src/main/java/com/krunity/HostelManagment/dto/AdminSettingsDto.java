package com.krunity.HostelManagment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/** Contracts for settings that personalize an administrator's workspace. */
public final class AdminSettingsDto {
    private AdminSettingsDto() {
    }

    public record Preferences(
            String timeZone,
            String dateFormat,
            int defaultPageSize,
            int systemRefreshSeconds,
            LocalDateTime updatedAt
    ) {
    }

    public record UpdatePreferencesRequest(
            @NotBlank String timeZone,
            @NotBlank String dateFormat,
            @NotNull Integer defaultPageSize,
            @NotNull Integer systemRefreshSeconds
    ) {
    }
}
