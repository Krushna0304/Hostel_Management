package com.krunity.HostelManagment.dto;

import com.krunity.HostelManagment.enums.ExtendAllotmentStatus;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Builder
@Getter
@Setter
public class ExtensionRequestResponse {
    private UUID requestId;
    private ExtendAllotmentStatus status;
    private String currentAgreementId;
    private LocalDate extensionStartDate;
    private LocalDate extensionEndDate;
    private BigDecimal activationAmount;
    private BigDecimal activationAmountBeforeAdjustment;
    private BigDecimal previousAgreementRefundableAmount;
    private BigDecimal settlementAdjustment;
    private BigDecimal totalAmount;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
    private String message;
}
