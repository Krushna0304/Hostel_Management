package com.krunity.HostelManagment.dto;

// ─── Request/Response DTOs ────────────────────────────────────────────────

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * DTO for delivery callback requests
 */
public class DeliveryCallbackRequest {
    @NotNull
    private UUID notificationId;

    @NotNull
    private String deliveryStatus;

    private String providerReference;
    private String failureReason;
    private String timestamp;

    // Getters and setters
    public UUID getNotificationId() { return notificationId; }
    public void setNotificationId(UUID notificationId) { this.notificationId = notificationId; }

    public String getDeliveryStatus() { return deliveryStatus; }
    public void setDeliveryStatus(String deliveryStatus) { this.deliveryStatus = deliveryStatus; }

    public String getProviderReference() { return providerReference; }
    public void setProviderReference(String providerReference) { this.providerReference = providerReference; }

    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }

    public String getTimestamp() { return timestamp; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }
}
