package com.krunity.HostelManagment.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * DTO for owner payment collection requests
 */
@Data
public  class OwnerCollectPaymentRequest {
    private BigDecimal amount;
    private String paymentMode; // "CASH" or "ONLINE"
    private UUID tenantId; // Required for room-based charges
    private String notes;
}
