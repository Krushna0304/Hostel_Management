package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.InstallmentResponse;
import com.krunity.HostelManagment.dto.TenantDashboardResponse;
import com.krunity.HostelManagment.enums.TransactionStatus;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.Agreement;
import com.krunity.HostelManagment.model.PaymentRequestSchedule;
import com.krunity.HostelManagment.model.RoomAllotment;
import com.krunity.HostelManagment.model.TenantPaymentPlan;
import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Transactional;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class TenantDashboardService {

    private final AllotmentService allotmentService;
    private final PaymentScheduleService paymentScheduleService;
    private final TenantAgreementSelectionService tenantAgreementSelectionService;

    public TenantDashboardService(
            AllotmentService allotmentService,
            PaymentScheduleService paymentScheduleService,
            TenantAgreementSelectionService tenantAgreementSelectionService) {

        this.allotmentService = allotmentService;
        this.paymentScheduleService = paymentScheduleService;
        this.tenantAgreementSelectionService = tenantAgreementSelectionService;
    }

    @Transactional(readOnly = true)
    public TenantDashboardResponse getTenantDashboard(UUID tenantId) {

        Agreement agreement =
                tenantAgreementSelectionService.selectForTenant(tenantId);

        RoomAllotment allotment =
                allotmentService.getCurrentAllotment(tenantId, agreement.getId());

        TenantPaymentPlan plan =
                getPaymentPlan(allotment);

        List<PaymentRequestSchedule> schedules =
                paymentScheduleService.getPaymentSchedules(plan.getPlanId());

        PaymentSummary summary =
                calculatePaymentSummary(schedules);

        return buildDashboardResponse(
                allotment,
                plan,
                schedules,
                summary
        );
    }

    private TenantPaymentPlan getPaymentPlan(RoomAllotment allotment) {

        TenantPaymentPlan plan = allotment.getPaymentPlanId();

        if (plan == null) {
            throw new NotFoundException(
                    "No payment plan found for current allotment"
            );
        }

        return plan;
    }


    private PaymentSummary calculatePaymentSummary(
            List<PaymentRequestSchedule> schedules) {

        long totalPaid = schedules.stream()
                .filter(this::isCompleted)
                .mapToLong(PaymentRequestSchedule::getPaidAmount)
                .sum();

        long totalPending = schedules.stream()
                .filter(this::isPending)
                .mapToLong(this::calculatePendingAmount)
                .sum();

        int overdueCount = (int) schedules.stream()
                .filter(this::isOverdue)
                .count();

        InstallmentResponse nextDue = schedules.stream()
                .filter(this::isPending)
                .min(Comparator.comparing(
                        PaymentRequestSchedule::getDueDate
                ))
                .map(this::toInstallmentResponse)
                .orElse(null);

        return new PaymentSummary(
                totalPaid,
                totalPending,
                overdueCount,
                nextDue
        );
    }

    private boolean isCompleted(PaymentRequestSchedule schedule) {
        return schedule.getPaymentStatus() ==
                TransactionStatus.COMPLETED;
    }

    private boolean isPending(PaymentRequestSchedule schedule) {

        TransactionStatus status = schedule.getPaymentStatus();

        return status == TransactionStatus.SCHEDULED
                || status == TransactionStatus.OVERDUE
                || status == TransactionStatus.PARTIALLY_PAID;
    }

    private boolean isOverdue(PaymentRequestSchedule schedule) {
        return schedule.getPaymentStatus() ==
                TransactionStatus.OVERDUE;
    }

    private long calculatePendingAmount(
            PaymentRequestSchedule schedule) {

        return schedule.getAmount()
                - schedule.getPaidAmount()
                + schedule.getLateFeeApplied();
    }

    private TenantDashboardResponse buildDashboardResponse(
            RoomAllotment allotment,
            TenantPaymentPlan plan,
            List<PaymentRequestSchedule> schedules,
            PaymentSummary summary) {

        TenantDashboardResponse response =
                new TenantDashboardResponse();

        setAllotmentDetails(response, allotment);
        setPlanDetails(response, plan);
        setPaymentDetails(response, schedules, summary);

        return response;
    }

    private void setAllotmentDetails(
            TenantDashboardResponse response,
            RoomAllotment allotment) {

        response.setAllotmentId(allotment.getAllotmentId());
        response.setRoomNumber(
                allotment.getRoom().getRoomNumber()
        );
        response.setHostelName(
                allotment.getRoom()
                        .getHostel()
                        .getHostelName()
        );
        response.setHostelAddress(
                allotment.getRoom()
                        .getHostel()
                        .getHostelAddress()
        );
        response.setFloorNumber(
                allotment.getRoom()
                        .getFloor()
                        .getFloorNumber()
        );
        response.setAllotmentStatus(
                allotment.getRoomAllotmentStatus().name()
        );
        response.setAllotmentDate(
                allotment.getStartDate()
        );
    }

    private void setPlanDetails(
            TenantDashboardResponse response,
            TenantPaymentPlan plan) {

        response.setPlanId(plan.getPlanId());
        response.setAgreementId(plan.getAgreementId());
        response.setInstallmentAmount(
                plan.getInstallmentAmount()
        );
        response.setPaymentFrequency(
                plan.getPaymentFrequency().name()
        );
        response.setStartDate(plan.getStartDate());
        response.setEndDate(plan.getEndDate());
        response.setPendingInstallments(
                plan.getPendingInstallments()
        );
    }

    private void setPaymentDetails(
            TenantDashboardResponse response,
            List<PaymentRequestSchedule> schedules,
            PaymentSummary summary) {

        response.setTotalPaid(summary.totalPaid());
        response.setTotalPending(summary.totalPending());
        response.setOverdueCount(summary.overdueCount());
        response.setNextDueInstallment(summary.nextDue());

        response.setInstallments(
                schedules.stream()
                        .map(this::toInstallmentResponse)
                        .toList()
        );
    }


    private InstallmentResponse toInstallmentResponse(
            PaymentRequestSchedule schedule) {

        InstallmentResponse response =
                new InstallmentResponse();

        response.setScheduleId(
                schedule.getScheduleId()
        );
        response.setInstallmentNumber(
                schedule.getInstallmentNumber()
        );
        response.setAmount(
                schedule.getAmount()
        );
        response.setDueDate(
                schedule.getDueDate()
        );
        response.setPaymentStatus(
                schedule.getPaymentStatus().name()
        );
        response.setPaidAmount(
                schedule.getPaidAmount()
        );
        response.setLateFeeApplied(
                schedule.getLateFeeApplied()
        );
        response.setPaidAt(
                schedule.getPaidAt()
        );
        response.setTransactionId(
                schedule.getTransactionId()
        );

        return response;
    }

    private record PaymentSummary(
            long totalPaid,
            long totalPending,
            int overdueCount,
            InstallmentResponse nextDue) {
    }
}
