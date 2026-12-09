package com.krunity.HostelManagment.Mapper;

import com.krunity.HostelManagment.dto.OtherChargeResponse;
import com.krunity.HostelManagment.model.OtherCharge;
import com.krunity.HostelManagment.model.OtherChargeInstallment;

import java.util.List;

public final class OtherChargeMapper {

    private OtherChargeMapper() {
    }

    public static OtherChargeResponse mapToResponse(
            OtherCharge charge,
            List<OtherChargeResponse.TenantSummary> roomTenants,
            List<OtherChargeInstallment> installments) {
        OtherChargeResponse.OtherChargeResponseBuilder builder = OtherChargeResponse.builder()
                .chargeId(charge.getChargeId())
                .chargeName(charge.getChargeName())
                .description(charge.getDescription())
                .amount(charge.getAmount())
                .category(charge.getCategory())
                .paymentStatus(charge.getPaymentStatus())
                .ownerId(charge.getOwner().getUserId())
                .ownerName(charge.getOwner().getDisplayName())
                .hostelId(charge.getHostel().getHostelId())
                .hostelName(charge.getHostel().getHostelName())
                .dueDate(charge.getDueDate())
                .paidDate(charge.getPaidDate())
                .paidAmount(charge.getPaidAmount())
                .remainingAmount(charge.getRemainingAmount())
                .installmentEnabled(charge.getInstallmentEnabled())
                .installmentCount(charge.getInstallmentCount())
                .installmentAmount(charge.getInstallmentAmount())
                .active(charge.getActive())
                .createdAt(charge.getCreatedAt())
                .updatedAt(charge.getUpdatedAt());

        if (charge.getTenant() != null) {
            builder.tenantId(charge.getTenant().getUserId())
                    .tenantName(charge.getTenant().getDisplayName());
        }

        if (charge.getRoom() != null) {
            builder.roomId(charge.getRoom().getRoomId())
                    .roomNumber(charge.getRoom().getRoomNumber())
                    .roomTenants(roomTenants);
        }

        if (Boolean.TRUE.equals(charge.getInstallmentEnabled())) {
            builder.installments(installments.stream()
                    .map(installment -> OtherChargeResponse.InstallmentSummary.builder()
                            .installmentId(installment.getInstallmentId())
                            .installmentNumber(installment.getInstallmentNumber())
                            .amount(installment.getAmount())
                            .dueDate(installment.getDueDate())
                            .paymentStatus(installment.getPaymentStatus())
                            .paidDate(installment.getPaidDate())
                            .paidAmount(installment.getPaidAmount())
                            .remainingAmount(installment.getRemainingAmount())
                            .isOverdue(installment.isOverdue())
                            .build())
                    .toList());
        }

        return builder.build();
    }
}
