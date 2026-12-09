package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.SystemManagementDto;
import com.krunity.HostelManagment.model.SystemConfiguration;
import com.krunity.HostelManagment.model.SystemMaintenanceAudit;
import com.krunity.HostelManagment.repository.HostelRepository;
import com.krunity.HostelManagment.repository.OwnerSubscriptionRepository;
import com.krunity.HostelManagment.repository.SystemConfigurationRepository;
import com.krunity.HostelManagment.repository.SystemMaintenanceAuditRepository;
import com.krunity.HostelManagment.repository.UserRepository;
import com.krunity.HostelManagment.util.SecurityUtils;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.lang.management.ManagementFactory;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Provides safe, platform-wide operations controls. Only maintenance mode is
 * configurable because it is actively enforced by the security filter.
 */
@Service
@Slf4j
public class SystemManagementService {
    private static final long CONFIGURATION_ID = 1L;

    private final SystemConfigurationRepository configurationRepository;
    private final SystemMaintenanceAuditRepository maintenanceAuditRepository;
    private final UserRepository userRepository;
    private final HostelRepository hostelRepository;
    private final OwnerSubscriptionRepository subscriptionRepository;
    private final DataSource dataSource;
    private final String applicationName;
    @Getter
    private volatile SystemManagementDto.MaintenanceSettings maintenanceSettings = defaultMaintenanceSettings();

    public SystemManagementService(
            SystemConfigurationRepository configurationRepository,
            SystemMaintenanceAuditRepository maintenanceAuditRepository,
            UserRepository userRepository,
            HostelRepository hostelRepository,
            OwnerSubscriptionRepository subscriptionRepository,
            DataSource dataSource,
            @Value("${spring.application.name:Hostel Management}") String applicationName
    ) {
        this.configurationRepository = configurationRepository;
        this.maintenanceAuditRepository = maintenanceAuditRepository;
        this.userRepository = userRepository;
        this.hostelRepository = hostelRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.dataSource = dataSource;
        this.applicationName = applicationName;
    }

    @PostConstruct
    void loadMaintenanceSettings() {
        try {
            maintenanceSettings = configurationRepository.findById(CONFIGURATION_ID)
                    .map(this::toMaintenanceSettings)
                    .orElseGet(SystemManagementService::defaultMaintenanceSettings);
        } catch (Exception exception) {
            // Never prevent startup because an optional operations setting cannot be read.
            log.warn("Unable to load system maintenance configuration; maintenance mode remains disabled", exception);
            maintenanceSettings = defaultMaintenanceSettings();
        }
    }

    @Transactional(readOnly = true)
    public SystemManagementDto.Overview getOverview() {
        LocalDateTime now = LocalDateTime.now();
        return new SystemManagementDto.Overview(
                applicationName,
                "UP",
                inspectDatabase(),
                new SystemManagementDto.PlatformMetrics(
                        userRepository.findByRole_NameAndIsAdminFalse("OWNER").size(),
                        userRepository.findByRole_NameAndIsAdminFalse("TENANT").size(),
                        hostelRepository.count(),
                        subscriptionRepository.findByIsActiveTrue().size()
                ),
                maintenanceSettings,
                now,
                Duration.between(Instant.ofEpochMilli(ManagementFactory.getRuntimeMXBean().getStartTime()), Instant.now()).getSeconds()
        );
    }

    public boolean isMaintenanceModeEnabled() {
        return maintenanceSettings.enabled();
    }

    @Transactional
    public SystemManagementDto.MaintenanceSettings updateMaintenance(
            SystemManagementDto.UpdateMaintenanceRequest request
    ) {
        String message = normalizeMessage(request.message());
        if (Boolean.TRUE.equals(request.enabled()) && message == null) {
            throw new IllegalArgumentException("A maintenance message is required before enabling maintenance mode.");
        }

        String changedBy = SecurityUtils.getCurrentUsername();
        SystemConfiguration configuration = configurationRepository.findById(CONFIGURATION_ID)
                .orElseGet(() -> SystemConfiguration.builder().configurationId(CONFIGURATION_ID).build());
        configuration.setMaintenanceMode(Boolean.TRUE.equals(request.enabled()));
        configuration.setMaintenanceMessage(message);
        configuration.setUpdatedBy(changedBy);

        SystemConfiguration saved = configurationRepository.saveAndFlush(configuration);
        maintenanceAuditRepository.save(SystemMaintenanceAudit.builder()
                .maintenanceMode(saved.isMaintenanceMode())
                .maintenanceMessage(saved.getMaintenanceMessage())
                .changedBy(changedBy)
                .build());

        maintenanceSettings = toMaintenanceSettings(saved);
        return maintenanceSettings;
    }

    @Transactional(readOnly = true)
    public SystemManagementDto.MaintenanceHistory getMaintenanceHistory() {
        List<SystemManagementDto.MaintenanceAuditEntry> entries = maintenanceAuditRepository
                .findAllByOrderByCreatedAtDesc(PageRequest.of(0, 10))
                .stream()
                .map(audit -> new SystemManagementDto.MaintenanceAuditEntry(
                        audit.isMaintenanceMode(), audit.getMaintenanceMessage(), audit.getChangedBy(), audit.getCreatedAt()))
                .toList();
        return new SystemManagementDto.MaintenanceHistory(entries);
    }

    private SystemManagementDto.DatabaseStatus inspectDatabase() {
        try (Connection connection = dataSource.getConnection()) {
            if (!connection.isValid(2)) {
                return new SystemManagementDto.DatabaseStatus("DOWN", null, null);
            }
            DatabaseMetaData metadata = connection.getMetaData();
            return new SystemManagementDto.DatabaseStatus("UP", metadata.getDatabaseProductName(), metadata.getDatabaseProductVersion());
        } catch (Exception exception) {
            log.warn("System management database health check failed", exception);
            return new SystemManagementDto.DatabaseStatus("DOWN", null, null);
        }
    }

    private SystemManagementDto.MaintenanceSettings toMaintenanceSettings(SystemConfiguration configuration) {
        return new SystemManagementDto.MaintenanceSettings(
                configuration.isMaintenanceMode(), configuration.getMaintenanceMessage(),
                configuration.getUpdatedAt(), configuration.getUpdatedBy());
    }

    private static SystemManagementDto.MaintenanceSettings defaultMaintenanceSettings() {
        return new SystemManagementDto.MaintenanceSettings(false, null, null, null);
    }

    private String normalizeMessage(String message) {
        return message == null || message.isBlank() ? null : message.trim();
    }

    public ResponseEntity<Map<String, Object>> ok(Object data) {
        return ResponseEntity.ok(Map.of("success", true, "data", data, "timestamp", LocalDateTime.now()));
    }
}
