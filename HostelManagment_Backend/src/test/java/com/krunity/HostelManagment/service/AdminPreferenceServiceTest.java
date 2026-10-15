package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.AdminSettingsDto;
import com.krunity.HostelManagment.model.AdminPreference;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.AdminPreferenceRepository;
import com.krunity.HostelManagment.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminPreferenceServiceTest {
    @Mock private AdminPreferenceRepository preferenceRepository;
    @Mock private UserRepository userRepository;
    @InjectMocks private AdminPreferenceService preferenceService;

    private User admin;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        admin = User.builder().userId(UUID.randomUUID()).username("admin").build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(admin, null, List.of()));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void savesValidatedPreferencesForCurrentAdministrator() {
        when(preferenceRepository.findByUser_UserId(admin.getUserId())).thenReturn(Optional.empty());
        when(userRepository.findById(admin.getUserId())).thenReturn(Optional.of(admin));
        when(preferenceRepository.saveAndFlush(any(AdminPreference.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AdminSettingsDto.Preferences saved = preferenceService.updateCurrentPreferences(
                new AdminSettingsDto.UpdatePreferencesRequest("UTC", "ISO", 50, 300));

        ArgumentCaptor<AdminPreference> preferenceCaptor = ArgumentCaptor.forClass(AdminPreference.class);
        verify(preferenceRepository).saveAndFlush(preferenceCaptor.capture());
        assertEquals("UTC", saved.timeZone());
        assertEquals(50, preferenceCaptor.getValue().getDefaultPageSize());
        assertEquals(300, preferenceCaptor.getValue().getSystemRefreshSeconds());
    }

    @Test
    void rejectsUnsupportedPreferenceValues() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> preferenceService.updateCurrentPreferences(
                        new AdminSettingsDto.UpdatePreferencesRequest("Mars/Olympus", "LOCAL", 20, 0)));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }
}
