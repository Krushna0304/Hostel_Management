package com.krunity.HostelManagment.dto;


// ─── Request/Response DTOs ────────────────────────────────────────────────


import com.krunity.HostelManagment.enums.NotificationType;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * DTO for urgent notification requests
 */
public class UrgentNotificationRequest {
    @NotNull
    private UUID allotmentId;

    @NotNull
    private NotificationType notificationType;

    private String customMessage;

    // Getters and setters
    public UUID getAllotmentId() { return allotmentId; }
    public void setAllotmentId(UUID allotmentId) { this.allotmentId = allotmentId; }

    public NotificationType getNotificationType() { return notificationType; }
    public void setNotificationType(NotificationType notificationType) { this.notificationType = notificationType; }

    public String getCustomMessage() { return customMessage; }
    public void setCustomMessage(String customMessage) { this.customMessage = customMessage; }
}
