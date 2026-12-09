package com.krunity.HostelManagment.dto;


import com.krunity.HostelManagment.enums.DeliveryStatus;
import jakarta.validation.constraints.NotNull;

/**
 * DTO for manual delivery status updates
 */
public  class ManualDeliveryStatusUpdate {
    @NotNull
    private DeliveryStatus deliveryStatus;

    private String reason;

    public DeliveryStatus getDeliveryStatus() { return deliveryStatus; }
    public void setDeliveryStatus(DeliveryStatus deliveryStatus) { this.deliveryStatus = deliveryStatus; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}