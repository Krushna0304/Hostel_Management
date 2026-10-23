package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.InstallmentResponse;
import com.krunity.HostelManagment.dto.OwnerCollectionSummaryResponse;
import com.krunity.HostelManagment.dto.TenantDashboardResponse;
import com.krunity.HostelManagment.enums.TransactionStatus;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.Agreement;
import com.krunity.HostelManagment.model.PaymentRequestSchedule;
import com.krunity.HostelManagment.model.RoomAllotment;
import com.krunity.HostelManagment.model.TenantPaymentPlan;
import com.krunity.HostelManagment.repository.PaymentRequestScheduleRepository;
import com.krunity.HostelManagment.repository.RoomAllotmentRepository;
import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class TenantDashboardService {

    private final RoomAllotmentRepository roomAllotmentRepository;
    private final PaymentRequestScheduleRepository scheduleRepository;
    private final TenantAgreementSelectionService tenantAgreementSelectionService;

    public TenantDashboardService(
            RoomAllotmentRepository roomAllotmentRepository,
            PaymentRequestScheduleRepository scheduleRepository,
            TenantAgreementSelectionService tenantAgreementSelectionService) {

        this.roomAllotmentRepository = roomAllotmentRepository;
        this.scheduleRepository = scheduleRepository;
        this.tenantAgreementSelectionService = tenantAgreementSelectionService;
    }

    @Transactional(readOnly = true)
    public TenantDashboardResponse getTenantDashboard(UUID tenantId) {

        Agreement agreement =
                tenantAgreementSelectionService.selectForTenant(tenantId);

        RoomAllotment allotment =
                getCurrentAllotment(tenantId, agreement.getId());

        TenantPaymentPlan plan =
                getPaymentPlan(allotment);

        List<PaymentRequestSchedule> schedules =
                getPaymentSchedules(plan.getPlanId());

        PaymentSummary summary =
                calculatePaymentSummary(schedules);

        return buildDashboardResponse(
                allotment,
                plan,
                schedules,
                summary
        );
    }

    private RoomAllotment getCurrentAllotment(
            UUID tenantId,
            String agreementId) {

        return roomAllotmentRepository
                .findByTenant_UserIdAndAgreementId(tenantId, agreementId)
                .orElseThrow(() ->
                        new NotFoundException(
                                "No room allotment found for selected agreement"
                        ));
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

    private List<PaymentRequestSchedule> getPaymentSchedules(UUID planId) {

        return scheduleRepository
                .findByTenantPaymentPlan_PlanIdOrderByInstallmentNumber(planId);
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

    public OwnerCollectionSummaryResponse getOwnerCollectionSummary(
            UUID ownerId) {

        List<RoomAllotment> allotments =
                roomAllotmentRepository
                        .findByRoom_Hostel_Owner_UserId(ownerId);

        long totalCollected = 0L;
        long totalPending = 0L;
        long totalOverdue = 0L;
        int overdueTenantsCount = 0;

        List<OwnerCollectionSummaryResponse.TenantCollectionRow> rows =
                new ArrayList<>();

        List<RoomAllotment> sortedAllotments = allotments.stream()
                .sorted(
                        Comparator.comparing(
                                RoomAllotment::getStartDate,
                                Comparator.nullsLast(
                                        Comparator.reverseOrder()
                                )
                        )
                )
                .toList();

        for (RoomAllotment allotment : sortedAllotments) {

            TenantPaymentPlan plan = allotment.getPaymentPlanId();

            if (plan == null) {
                continue;
            }

            List<PaymentRequestSchedule> schedules =
                    getPaymentSchedules(plan.getPlanId());

            long tenantPaid = calculateTenantPaid(schedules);

            long tenantPending = calculateTenantPending(schedules);

            List<PaymentRequestSchedule> overdueSchedules =
                    getOverdueSchedules(schedules);

            long tenantOverdue =
                    calculateTenantOverdue(overdueSchedules);

            totalCollected += tenantPaid;
            totalPending += tenantPending;
            totalOverdue += tenantOverdue;

            if (!overdueSchedules.isEmpty()) {
                overdueTenantsCount++;
            }

            rows.add(
                    buildTenantCollectionRow(
                            allotment,
                            plan,
                            overdueSchedules,
                            tenantOverdue
                    )
            );
        }

        return buildOwnerCollectionResponse(
                totalCollected,
                totalPending,
                totalOverdue,
                overdueTenantsCount,
                rows
        );
    }

    private long calculateTenantPaid(
            List<PaymentRequestSchedule> schedules) {

        return schedules.stream()
                .filter(this::isCompleted)
                .mapToLong(PaymentRequestSchedule::getPaidAmount)
                .sum();
    }

    private long calculateTenantPending(
            List<PaymentRequestSchedule> schedules) {

        return schedules.stream()
                .filter(s ->
                        s.getPaymentStatus() ==
                                TransactionStatus.SCHEDULED
                                || s.getPaymentStatus() ==
                                TransactionStatus.PARTIALLY_PAID
                )
                .mapToLong(s ->
                        s.getAmount() - s.getPaidAmount()
                )
                .sum();
    }

    private List<PaymentRequestSchedule> getOverdueSchedules(
            List<PaymentRequestSchedule> schedules) {

        return schedules.stream()
                .filter(this::isOverdue)
                .toList();
    }

    private long calculateTenantOverdue(
            List<PaymentRequestSchedule> overdueSchedules) {

        return overdueSchedules.stream()
                .mapToLong(s ->
                        s.getAmount()
                                - s.getPaidAmount()
                                + s.getLateFeeApplied()
                )
                .sum();
    }

    private OwnerCollectionSummaryResponse.TenantCollectionRow
    buildTenantCollectionRow(
            RoomAllotment allotment,
            TenantPaymentPlan plan,
            List<PaymentRequestSchedule> overdueSchedules,
            long tenantOverdue) {

        OwnerCollectionSummaryResponse.TenantCollectionRow row =
                new OwnerCollectionSummaryResponse.TenantCollectionRow();

        row.setTenantId(
                allotment.getTenant()
                        .getUserId()
                        .toString()
        );

        row.setTenantName(
                allotment.getTenant().getDisplayName()
        );

        row.setRoomNumber(
                allotment.getRoom().getRoomNumber()
        );

        row.setHostelName(
                allotment.getRoom()
                        .getHostel()
                        .getHostelName()
        );

        row.setInstallmentAmount(
                plan.getInstallmentAmount()
        );

        row.setPendingInstallments(
                plan.getPendingInstallments()
        );

        row.setOverdueInstallments(
                overdueSchedules.size()
        );

        row.setTotalOverdueAmount(
                tenantOverdue
        );

        row.setAgreementId(
                plan.getAgreementId()
        );

        row.setPlanId(
                plan.getPlanId().toString()
        );

        row.setStartDate(
                plan.getStartDate()
        );

        row.setEndDate(
                plan.getEndDate()
        );

        return row;
    }

    private OwnerCollectionSummaryResponse buildOwnerCollectionResponse(
            long totalCollected,
            long totalPending,
            long totalOverdue,
            int overdueTenantsCount,
            List<OwnerCollectionSummaryResponse.TenantCollectionRow> rows) {

        OwnerCollectionSummaryResponse response =
                new OwnerCollectionSummaryResponse();

        response.setTotalCollected(totalCollected);
        response.setTotalPending(totalPending);
        response.setTotalOverdue(totalOverdue);
        response.setActiveTenants(rows.size());
        response.setOverdueTenantsCount(overdueTenantsCount);
        response.setTenants(rows);

        return response;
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
