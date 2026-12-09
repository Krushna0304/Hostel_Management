package com.krunity.HostelManagment.dto;

import com.krunity.HostelManagment.controller.NotificationDeliveryController;
import jakarta.validation.constraints.NotNull;

/**
 * DTO for bulk delivery callback requests
 */
public class BulkDeliveryCallbackRequest {
    @NotNull
    private java.util.List<DeliveryCallbackRequest> updates;

    public java.util.List<DeliveryCallbackRequest> getUpdates() { return updates; }
    public void setUpdates(java.util.List<DeliveryCallbackRequest> updates) { this.updates = updates; }
}