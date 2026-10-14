package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.SystemManagementDto;
import com.krunity.HostelManagment.model.SystemConfiguration;
import com.krunity.HostelManagment.model.SystemMaintenanceAudit;
import com.krunity.HostelManagment.repository.HostelRepository;
import com.krunity.HostelManagment.repository.OwnerSubscriptionRepository;
import com.krunity.HostelManagment.repository.SystemConfigurationRepository;
import com.krunity.HostelManagment.repository.SystemMaintenanceAuditRepository;
import com.krunity.HostelManagment.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.web.server.ResponseStatusException;

import javax.sql.DataSource;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SystemManagementServiceTest {
    @Mock private SystemConfigurationRepository configurationRepository;
    @Mock private SystemMaintenanceAuditRepository maintenanceAuditRepository;
    @Mock private UserRepository userRepository;
    @Mock private HostelRepository hostelRepository;
    @Mock private OwnerSubscriptionRepository subscriptionRepository;
    @Mock private DataSource dataSource;

    @InjectMocks private SystemManagementService systemManagementService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void enablingMaintenanceRequiresMessage() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> systemManagementService.updateMaintenance(
                        new SystemManagementDto.UpdateMaintenanceRequest(true, "  ")));

        assertEquals(400, exception.getStatusCode().value());
        assertFalse(systemManagementService.isMaintenanceModeEnabled());
    }

    @Test
    void updateMaintenancePersistsAuditsAndCachesEnabledPolicy() {
        SystemConfiguration configuration = SystemConfiguration.builder()
                .configurationId(1L)
                .maintenanceMode(false)
                .updatedAt(LocalDateTime.now())
                .build();
        when(configurationRepository.findById(1L)).thenReturn(Optional.of(configuration));
        when(configurationRepository.saveAndFlush(any(SystemConfiguration.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SystemManagementDto.MaintenanceSettings result = systemManagementService.updateMaintenance(
                new SystemManagementDto.UpdateMaintenanceRequest(true, "Scheduled maintenance until 2 PM"));

        ArgumentCaptor<SystemMaintenanceAudit> auditCaptor = ArgumentCaptor.forClass(SystemMaintenanceAudit.class);
        verify(maintenanceAuditRepository).save(auditCaptor.capture());
        assertTrue(result.enabled());
        assertTrue(systemManagementService.isMaintenanceModeEnabled());
        assertEquals("Scheduled maintenance until 2 PM", auditCaptor.getValue().getMaintenanceMessage());
    }
}
