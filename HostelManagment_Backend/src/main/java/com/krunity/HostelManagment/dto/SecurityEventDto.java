package com.krunity.HostelManagment.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record SecurityEventDto(UUID eventId, UUID userId, String username, String eventType,
                               boolean success, String ipAddress, String userAgent, LocalDateTime createdAt) {}
