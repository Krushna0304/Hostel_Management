package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.AdminSettingsDto;
import com.krunity.HostelManagment.service.AdminPreferenceService;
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

/** Personal workspace preferences for the currently authenticated administrator. */
@RestController
@RequestMapping("/admin/settings")
@PreAuthorize("hasRole('ADMIN')")
public class AdminSettingsController {
    private final AdminPreferenceService preferenceService;

    public AdminSettingsController(AdminPreferenceService preferenceService) {
        this.preferenceService = preferenceService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getSettings() {
        return ok(preferenceService.getCurrentPreferences());
    }

    @PutMapping
    public ResponseEntity<Map<String, Object>> updateSettings(
            @RequestBody @Valid AdminSettingsDto.UpdatePreferencesRequest request
    ) {
        return ok(preferenceService.updateCurrentPreferences(request));
    }

    private ResponseEntity<Map<String, Object>> ok(Object data) {
        return ResponseEntity.ok(Map.of("success", true, "data", data, "timestamp", LocalDateTime.now()));
    }
}
