package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.enums.TransactionStatus;
import com.krunity.HostelManagment.model.PaymentRequestSchedule;
import com.krunity.HostelManagment.model.RoomAgreementPlan;
import com.krunity.HostelManagment.model.TenantPaymentPlan;
import com.krunity.HostelManagment.model.Transaction;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.model.RoomAllotment;
import com.krunity.HostelManagment.dto.InstallmentResponse;
import com.krunity.HostelManagment.dto.PaymentLedgerResponse;
import com.krunity.HostelManagment.dto.RecordPaymentRequest;
import com.krunity.HostelManagment.enums.TransactionMode;
import com.krunity.HostelManagment.enums.RoomAllotmentStatus;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.repository.PaymentRequestScheduleRepository;
import com.krunity.HostelManagment.repository.TenantPaymentPlanRepository;
import com.krunity.HostelManagment.repository.TransactionRepository;
import com.krunity.HostelManagment.repository.RoomAllotmentRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class PaymentScheduleService {

    @Autowired
    private PaymentRequestScheduleRepository scheduleRepository;

    @Autowired
    private TenantPaymentPlanRepository paymentPlanRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private RoomAllotmentRepository roomAllotmentRepository;

    @Autowired
    private TenantAgreementSelectionService tenantAgreementSelectionService;
    
    @Autowired
    private CashPaymentOtpService cashPaymentOtpService;
    
    @Autowired
    private PaymentService paymentService;

    /**
     * Generates the full installment schedule for a tenant after agreement activation.
     * Called from AgreementService.activateAgreement().
     * 
     * Enhanced to:
     * - Calculate installment dates based on months per installment interval
     * - Mark first installment as COMPLETED (paid during activation)
     * - Generate dates based on calculated interval from plan configuration
     * - Link first installment to activation transaction
     */
    @Transactional
    public List<PaymentRequestSchedule> generateSchedule(
            TenantPaymentPlan plan,
            RoomAgreementPlan planSnapshot,
            Transaction activationTransaction
    ) {
        int totalInstallments = plan.getPendingInstallments() != null ? plan.getPendingInstallments() : 12;
        LocalDate startDate = plan.getStartDate();
        long installmentAmount = plan.getInstallmentAmount();

        // Determine due day from plan snapshot, default to 5th of each month
        int dueDayOfMonth = 5;
        if (planSnapshot != null
                && planSnapshot.getPaymentModel() != null
                && planSnapshot.getPaymentModel().getDueDayOfMonth() != null) {
            dueDayOfMonth = planSnapshot.getPaymentModel().getDueDayOfMonth();
        }

        // Calculate months per installment based on plan configuration
        int monthsPerInstallment = 1; // Default to monthly
        boolean isNotFixed = AgreementService.isNotFixedDuration(planSnapshot);
        if (!isNotFixed && planSnapshot != null && planSnapshot.getDuration() != null && planSnapshot.getPaymentModel() != null
                && planSnapshot.getDuration().getValue() != null) {
            int totalDurationMonths = planSnapshot.getDuration().getValue();
            int numberOfInstallments = planSnapshot.getPaymentModel().getInstallments();
            if (numberOfInstallments > 0) {
                monthsPerInstallment = Math.max(1, (int) Math.ceil((double) totalDurationMonths / numberOfInstallments));
            }
        }

        List<PaymentRequestSchedule> schedules = new ArrayList<>();
        for (int i = 0; i < totalInstallments; i++) {
            LocalDate dueDate;
            
            if (i == 0) {
                // First installment: use agreement start date directly
                dueDate = startDate;
            } else {
                // Subsequent installments: use configured due day of month
                LocalDate monthBase = startDate.plusMonths(i * monthsPerInstallment);
                // Clamp day to last day of month (e.g. Feb 28/29)
                int day = Math.min(dueDayOfMonth, monthBase.lengthOfMonth());
                dueDate = monthBase.withDayOfMonth(day);
            }

            // First installment is marked as COMPLETED (paid during activation)
            boolean isFirstInstallment = (i == 0);
            TransactionStatus status = isFirstInstallment ? TransactionStatus.COMPLETED : TransactionStatus.SCHEDULED;
            long paidAmount = isFirstInstallment ? installmentAmount : 0L;
            LocalDateTime paidAt = isFirstInstallment ? LocalDateTime.now() : null;
            UUID transactionId = isFirstInstallment && activationTransaction != null ? activationTransaction.getTransactionId() : null;

            PaymentRequestSchedule schedule = PaymentRequestSchedule.builder()
                    .tenantPaymentPlan(plan)
                    .installmentNumber(i + 1)
                    .amount(installmentAmount)
                    .dueDate(dueDate)
                    .paymentStatus(status)
                    .paidAmount(paidAmount)
                    .paidAt(paidAt)
                    .transactionId(transactionId)
                    .lateFeeApplied(0L)
                    .build();

            schedules.add(schedule);
        }

        // Set end date on the payment plan based on agreement duration, not last installment date
        // For prepaid plans, the agreement covers the full duration regardless of payment schedule
        // Example: 12-month plan with 3 installments still covers 12 months, not just until last payment
        if (planSnapshot != null && planSnapshot.getDuration() != null) {
            // Calculate actual agreement end date based on plan duration
            int durationValue = planSnapshot.getDuration().getValue();
            String durationUnit = planSnapshot.getDuration().getUnit();
            
            LocalDate agreementEndDate;
            if ("YEAR".equalsIgnoreCase(durationUnit)) {
                agreementEndDate = startDate.plusYears(durationValue);
            } else {
                // Default to months for "MONTH" or any other unit
                agreementEndDate = startDate.plusMonths(durationValue);
            }
            
            plan.setEndDate(agreementEndDate);
        } else if (!schedules.isEmpty()) {
            // Fallback to last installment date if no duration info available
            plan.setEndDate(schedules.get(schedules.size() - 1).getDueDate());
        }
        
        // Update pending installments count (subtract 1 since first is already paid)
        if (plan.getPendingInstallments() != null && plan.getPendingInstallments() > 0) {
            plan.setPendingInstallments(plan.getPendingInstallments() - 1);
        }
        
        paymentPlanRepository.save(plan);

        return scheduleRepository.saveAll(schedules);
    }

    /**
     * Creates a schedule for a tenant who was already living in the property.
     * Unlike QR activation, no installment is inferred as paid.
     */
    @Transactional
    public List<PaymentRequestSchedule> generateOnboardingSchedule(TenantPaymentPlan plan, RoomAgreementPlan planSnapshot) {
        int total = plan.getPendingInstallments() != null ? plan.getPendingInstallments() : 12;
        LocalDate start = plan.getStartDate();
        int dueDay = planSnapshot != null && planSnapshot.getPaymentModel() != null
                && planSnapshot.getPaymentModel().getDueDayOfMonth() != null
                ? planSnapshot.getPaymentModel().getDueDayOfMonth() : 5;
        int monthsPerInstallment = 1;
        if (!AgreementService.isNotFixedDuration(planSnapshot) && planSnapshot != null
                && planSnapshot.getDuration() != null && planSnapshot.getDuration().getValue() != null
                && planSnapshot.getPaymentModel() != null && planSnapshot.getPaymentModel().getInstallments() != null
                && planSnapshot.getPaymentModel().getInstallments() > 0) {
            monthsPerInstallment = Math.max(1, (int) Math.ceil((double) planSnapshot.getDuration().getValue()
                    / planSnapshot.getPaymentModel().getInstallments()));
        }
        List<PaymentRequestSchedule> schedules = new ArrayList<>();
        for (int i = 0; i < total; i++) {
            LocalDate base = start.plusMonths((long) i * monthsPerInstallment);
            LocalDate due = i == 0 ? start : base.withDayOfMonth(Math.min(dueDay, base.lengthOfMonth()));
            schedules.add(PaymentRequestSchedule.builder().tenantPaymentPlan(plan).installmentNumber(i + 1)
                    .amount(plan.getInstallmentAmount()).dueDate(due).paymentStatus(TransactionStatus.SCHEDULED)
                    .paidAmount(0L).lateFeeApplied(0L).build());
        }
        if (planSnapshot != null && planSnapshot.getDuration() != null && planSnapshot.getDuration().getValue() != null) {
            plan.setEndDate("YEAR".equalsIgnoreCase(planSnapshot.getDuration().getUnit())
                    ? start.plusYears(planSnapshot.getDuration().getValue()) : start.plusMonths(planSnapshot.getDuration().getValue()));
        }
        paymentPlanRepository.save(plan);
        return scheduleRepository.saveAll(schedules);
    }

    /**
     * Overloaded method for backward compatibility
     * Also calculates agreement end date based on plan duration, not installment dates
     */
    @Transactional
    public List<PaymentRequestSchedule> generateSchedule(
            TenantPaymentPlan plan,
            RoomAgreementPlan planSnapshot
    ) {
        return generateSchedule(plan, planSnapshot, null);
    }

    /**
     * Returns the full payment schedule for a tenant (all installments).
     */
    public PaymentLedgerResponse getTenantLedger(UUID tenantId) {
          TenantPaymentPlan plan = resolveCurrentPaymentPlan(tenantId);
          return getPaymentPlanLedger(plan);
    }

    /** Returns the ledger for one specific agreement payment plan. */
    public PaymentLedgerResponse getPaymentPlanLedger(TenantPaymentPlan plan) {

        List<PaymentRequestSchedule> schedules =
                scheduleRepository.findByTenantPaymentPlan_PlanIdOrderByInstallmentNumber(plan.getPlanId());

        // Installments are already sorted by installment number from the database
        List<InstallmentResponse> installments = schedules.stream()
                .map(this::toInstallmentResponse)
                .collect(Collectors.toList());

        long totalPaid = schedules.stream()
                .filter(s -> s.getPaymentStatus() == TransactionStatus.COMPLETED)
                .mapToLong(PaymentRequestSchedule::getPaidAmount)
                .sum();

        long totalPending = schedules.stream()
                .filter(s -> s.getPaymentStatus() == TransactionStatus.SCHEDULED
                        || s.getPaymentStatus() == TransactionStatus.OVERDUE
                        || s.getPaymentStatus() == TransactionStatus.PARTIALLY_PAID)
                .mapToLong(s -> s.getAmount() - s.getPaidAmount() + s.getLateFeeApplied())
                .sum();

        long overdueCount = schedules.stream()
                .filter(s -> s.getPaymentStatus() == TransactionStatus.OVERDUE)
                .count();

        PaymentLedgerResponse response = new PaymentLedgerResponse();
        response.setPlanId(plan.getPlanId());
        response.setAgreementId(plan.getAgreementId());
        response.setInstallmentAmount(plan.getInstallmentAmount());
        response.setPaymentFrequency(plan.getPaymentFrequency().name());
        response.setStartDate(plan.getStartDate());
        response.setEndDate(plan.getEndDate());
        response.setTotalPaid(totalPaid);
        response.setTotalPending(totalPending);
        response.setOverdueCount((int) overdueCount);
        response.setInstallments(installments);
        return response;
    }

    /**
     * Records a payment against a specific installment.
     * Supports full and partial payments with both CASH (OTP) and ONLINE (Razorpay) modes.
     */
    @Transactional
    public InstallmentResponse recordTenantPayment(
            UUID scheduleId,
            RecordPaymentRequest request,
            User tenant) {
        PaymentRequestSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new NotFoundException("Installment not found"));

        if (schedule.getTenantPaymentPlan() == null
                || schedule.getTenantPaymentPlan().getTenant() == null
                || !tenant.getUserId().equals(schedule.getTenantPaymentPlan().getTenant().getUserId())) {
            throw new AccessDeniedException("You are not authorized to pay this installment");
        }

        RoomAllotment allotment = roomAllotmentRepository
                .findByTenant_UserIdAndRoomAllotmentStatusIn(
                        tenant.getUserId(),
                        RoomAllotmentStatus.occupyingStatuses())
                .stream()
                .findFirst()
                .orElseThrow(() -> new NotFoundException("No active allotment found"));

        if (allotment.getRoom() == null
                || allotment.getRoom().getHostel() == null
                || allotment.getRoom().getHostel().getOwner() == null) {
            throw new NotFoundException("No owner found for tenant's active allotment");
        }

        User owner = allotment.getRoom().getHostel().getOwner();
        return recordPayment(schedule, request, tenant, owner);
    }

    @Transactional
    public InstallmentResponse recordPayment(UUID scheduleId, RecordPaymentRequest request, User tenant, User owner) {
        PaymentRequestSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new NotFoundException("Installment not found"));
        return recordPayment(schedule, request, tenant, owner);
    }

    private InstallmentResponse recordPayment(
            PaymentRequestSchedule schedule,
            RecordPaymentRequest request,
            User tenant,
            User owner) {
        if (schedule.getPaymentStatus() == TransactionStatus.COMPLETED) {
            throw new IllegalStateException("This installment is already fully paid");
        }

        long totalDue = schedule.getAmount() + schedule.getLateFeeApplied() - schedule.getPaidAmount();
        long paying = request.getAmount();

        if (paying <= 0 || paying > totalDue) {
            throw new IllegalArgumentException("Payment amount must be between 1 and " + totalDue);
        }

        // Determine payment mode
        TransactionMode paymentMode = request.getPaymentMode() != null ? request.getPaymentMode() : TransactionMode.CASH;
        boolean otpVerified = false;
        
        // Handle payment verification based on mode
        if (paymentMode == TransactionMode.CASH) {
            // Special handling for owner collections
            if ("OWNER_COLLECTION".equals(request.getOtp())) {
                otpVerified = true;
            } else {
                if (request.getOtp() == null || request.getOtp().trim().isEmpty()) {
                    throw new IllegalArgumentException("OTP is required for cash payment");
                }
                otpVerified = cashPaymentOtpService.verifyInstallmentOtp(schedule.getScheduleId(), request.getOtp());
                if (!otpVerified) {
                    throw new IllegalArgumentException("Invalid or expired OTP");
                }
            }
        } else if (paymentMode == TransactionMode.ONLINE) {
            // Verify online payment
            if (request.getRazorpayOrderId() == null || request.getRazorpayPaymentId() == null) {
                throw new IllegalArgumentException("Payment details are required for online payment");
            }
            
            // Verify payment signature
            com.krunity.HostelManagment.dto.VerifyPaymentRequest verifyRequest = 
                new com.krunity.HostelManagment.dto.VerifyPaymentRequest();
            verifyRequest.setOrderId(request.getRazorpayOrderId());
            verifyRequest.setPaymentId(request.getRazorpayPaymentId());
            verifyRequest.setSignature(request.getRazorpaySignature());
            
            com.krunity.HostelManagment.dto.VerifyPaymentResponse verifyResponse = 
                paymentService.verifyInstallmentPayment(verifyRequest);
            
            if (!verifyResponse.isVerified()) {
                throw new IllegalArgumentException("Payment verification failed");
            }
            otpVerified = true; // Mark as verified for online payments
        }

        // Record transaction
        String transactionReason = "OWNER_COLLECTION".equals(request.getOtp()) 
            ? "Installment #" + schedule.getInstallmentNumber() + " payment (collected by owner)"
            : "Installment #" + schedule.getInstallmentNumber() + " payment";

        Transaction transaction = Transaction.builder()
                .planId(schedule.getTenantPaymentPlan())
                .fromUser(tenant)
                .toUser(owner)
                .amount(paying)
                .mode(paymentMode)
                .status(TransactionStatus.COMPLETED)
                .reason(transactionReason)
                .otpVerified(otpVerified)
                .build();
        transaction = transactionRepository.save(transaction);

        // Update schedule
        schedule.setPaidAmount(schedule.getPaidAmount() + paying);
        schedule.setTransactionId(transaction.getTransactionId());

        if (schedule.getPaidAmount() >= schedule.getAmount() + schedule.getLateFeeApplied()) {
            schedule.setPaymentStatus(TransactionStatus.COMPLETED);
            schedule.setPaidAt(LocalDateTime.now());
            // Decrement pending installments on the plan
            TenantPaymentPlan plan = schedule.getTenantPaymentPlan();
            if (plan.getPendingInstallments() != null && plan.getPendingInstallments() > 0) {
                plan.setPendingInstallments(plan.getPendingInstallments() - 1);
                paymentPlanRepository.save(plan);
            }
        } else {
            schedule.setPaymentStatus(TransactionStatus.PARTIALLY_PAID);
        }

        schedule = scheduleRepository.save(schedule);
        return toInstallmentResponse(schedule);
    }

    private TenantPaymentPlan resolveCurrentPaymentPlan(UUID tenantId) {
        com.krunity.HostelManagment.model.Agreement agreement =
                tenantAgreementSelectionService.selectForTenant(tenantId);
        RoomAllotment allotment = roomAllotmentRepository
                .findByTenant_UserIdAndAgreementId(tenantId, agreement.getId())
                .orElseThrow(() -> new NotFoundException("No allotment found for selected agreement"));
        if (allotment.getPaymentPlanId() == null) {
            throw new NotFoundException("No payment plan found for current allotment");
        }
        return allotment.getPaymentPlanId();
    }

    private InstallmentResponse toInstallmentResponse(PaymentRequestSchedule s) {
        InstallmentResponse r = new InstallmentResponse();
        r.setScheduleId(s.getScheduleId());
        r.setInstallmentNumber(s.getInstallmentNumber());
        r.setAmount(s.getAmount());
        r.setDueDate(s.getDueDate());
        r.setPaymentStatus(s.getPaymentStatus().name());
        r.setPaidAmount(s.getPaidAmount());
        r.setLateFeeApplied(s.getLateFeeApplied());
        r.setPaidAt(s.getPaidAt());
        r.setTransactionId(s.getTransactionId());
        // Populate payment mode from the linked transaction when available
        if (s.getTransactionId() != null) {
            transactionRepository.findById(s.getTransactionId())
                    .ifPresent(tx -> r.setPaymentMode(tx.getMode().name()));
        }
        return r;
    }

    public List<PaymentRequestSchedule> getPaymentSchedules(UUID planId) {
        return scheduleRepository
                .findByTenantPaymentPlan_PlanIdOrderByInstallmentNumber(planId);
    }

    public List<PaymentRequestSchedule> getPaymentSchedulesByPlan(TenantPaymentPlan paymentPlan) {
        return
                scheduleRepository.findByTenantPaymentPlan(paymentPlan);
    }

    public void updateSchedules(List<PaymentRequestSchedule> schedules) {
        scheduleRepository.saveAll(schedules);
    }
}
