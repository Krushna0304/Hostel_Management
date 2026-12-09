package com.krunity.HostelManagment.Mapper;

import com.krunity.HostelManagment.dto.InstallmentSummaryResponse;
import com.krunity.HostelManagment.model.PaymentRequestSchedule;

public class SummaryMapper {

    public static InstallmentSummaryResponse mapToInstallmentSummaryResponse(PaymentRequestSchedule schedule) {
        return InstallmentSummaryResponse.builder()
                .scheduleId(schedule.getScheduleId())
                .installmentNumber(schedule.getInstallmentNumber())
                .amount(schedule.getAmount())
                .dueDate(schedule.getDueDate())
                .paymentStatus(schedule.getPaymentStatus())
                .paidAmount(schedule.getPaidAmount())
                .paidAt(schedule.getPaidAt())
                .lateFeeApplied(schedule.getLateFeeApplied())
                .transactionId(schedule.getTransactionId())
                .build();
    }

}
