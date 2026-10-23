package com.krunity.HostelManagment.dto;

import com.krunity.HostelManagment.enums.AgreementStatus;
import com.krunity.HostelManagment.enums.AgreementType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Read-only agreement fields intended for the platform admin monitoring view. */
public record AdminAgreementMonitoringDto(
        String id,
        AgreementType type,
        AgreementStatus status,
        UUID ownerId,
        String ownerName,
        UUID userId,
        String tenantName,
        String tenantMobileNumber,
        String hostelName,
        String roomNumber,
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal rent,
        BigDecimal deposit,
        Instant createdAt,
        Instant activatedAt
) {}
