package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.AdminSettingsDto;
import com.krunity.HostelManagment.model.AdminPreference;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.AdminPreferenceRepository;
import com.krunity.HostelManagment.repository.UserRepository;
import com.krunity.HostelManagment.util.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;
import java.util.UUID;

/** Stores only preferences that are consumed by the admin web workspace. */
@Service
public class AdminPreferenceService {
    private static final Set<String> SUPPORTED_TIME_ZONES = Set.of(
            "Asia/Kolkata", "UTC", "Asia/Dubai", "Asia/Singapore", "Europe/London"
    );
    private static final Set<String> SUPPORTED_DATE_FORMATS = Set.of("LOCAL", "ISO");
    private static final Set<Integer> SUPPORTED_PAGE_SIZES = Set.of(10, 20, 50, 100);
    private static final Set<Integer> SUPPORTED_REFRESH_SECONDS = Set.of(0, 60, 300, 600);

    private final AdminPreferenceRepository preferenceRepository;
    private final UserRepository userRepository;

    public AdminPreferenceService(AdminPreferenceRepository preferenceRepository, UserRepository userRepository) {
        this.preferenceRepository = preferenceRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public AdminSettingsDto.Preferences getCurrentPreferences() {
        UUID userId = currentUserId();
        return preferenceRepository.findByUser_UserId(userId)
                .map(this::toDto)
                .orElseGet(AdminPreferenceService::defaultPreferences);
    }

    @Transactional
    public AdminSettingsDto.Preferences updateCurrentPreferences(AdminSettingsDto.UpdatePreferencesRequest request) {
        validate(request);
        UUID userId = currentUserId();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Administrator account was not found."));
        AdminPreference preference = preferenceRepository.findByUser_UserId(userId)
                .orElseGet(() -> AdminPreference.builder().user(user).build());

        preference.setTimeZone(request.timeZone());
        preference.setDateFormat(request.dateFormat());
        preference.setDefaultPageSize(request.defaultPageSize());
        preference.setSystemRefreshSeconds(request.systemRefreshSeconds());
        return toDto(preferenceRepository.saveAndFlush(preference));
    }

    private void validate(AdminSettingsDto.UpdatePreferencesRequest request) {
        if (!SUPPORTED_TIME_ZONES.contains(request.timeZone())
                || !SUPPORTED_DATE_FORMATS.contains(request.dateFormat())
                || !SUPPORTED_PAGE_SIZES.contains(request.defaultPageSize())
                || !SUPPORTED_REFRESH_SECONDS.contains(request.systemRefreshSeconds())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "One or more workspace preference values are not supported.");
        }
    }

    private UUID currentUserId() {
        UUID userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "An authenticated administrator is required.");
        }
        return userId;
    }

    private AdminSettingsDto.Preferences toDto(AdminPreference preference) {
        return new AdminSettingsDto.Preferences(
                preference.getTimeZone(), preference.getDateFormat(), preference.getDefaultPageSize(),
                preference.getSystemRefreshSeconds(), preference.getUpdatedAt());
    }

    private static AdminSettingsDto.Preferences defaultPreferences() {
        return new AdminSettingsDto.Preferences("Asia/Kolkata", "LOCAL", 20, 0, null);
    }
}
