package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.TenantDashboardResponse;
import com.krunity.HostelManagment.dto.PaymentLedgerResponse;
import com.krunity.HostelManagment.dto.RoomAllotmentStatusResponse;
import com.krunity.HostelManagment.dto.InstallmentResponse;
import com.krunity.HostelManagment.dto.RecordPaymentRequest;
import com.krunity.HostelManagment.service.TenantDashboardService;
import com.krunity.HostelManagment.service.UserService;
import com.krunity.HostelManagment.service.PaymentScheduleService;
import com.krunity.HostelManagment.service.AllotmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/tenant")
@PreAuthorize("hasRole('TENANT')")
public class TenantController {

    private final TenantDashboardService tenantDashboardService;;
    private final UserService userService;
    private final PaymentScheduleService paymentScheduleService;
    private final AllotmentService allotmentService;


//  Returns the tenant's room allotment info + payment plan summary + next due installment.
    @GetMapping("/dashboard")
    public ResponseEntity<TenantDashboardResponse> getMyDashboard() {
            UUID tenantId = userService.getLoggedInUserId();
            TenantDashboardResponse response = tenantDashboardService.getTenantDashboard(tenantId);
            return ResponseEntity.ok(response);
    }

//  Returns the full installment schedule with status for the logged-in tenant.
    @GetMapping("/payment-schedule")
    @Transactional
    public ResponseEntity<PaymentLedgerResponse> getMyPaymentSchedule() {
            UUID tenantId = userService.getLoggedInUserId();
            PaymentLedgerResponse ledger = paymentScheduleService.getTenantLedger(tenantId);
            return ResponseEntity.ok(ledger);
    }

//  Tenant marks their physical arrival, transitioning UPCOMING → ACTIVE.
    @PostMapping("/allotments/{allotmentId}/arrival")
    public ResponseEntity<RoomAllotmentStatusResponse> markArrival(@PathVariable UUID allotmentId) {
            UUID tenantId = userService.getLoggedInUserId();
        RoomAllotmentStatusResponse roomAllotmentStatusResponse = allotmentService.markArrival(allotmentId, tenantId);
            return ResponseEntity.ok(roomAllotmentStatusResponse);
    }

//  Tenant confirms they have physically vacated. LEFT is set only when the owner also confirms.
    @PostMapping("/allotments/{allotmentId}/confirm-left")
    public ResponseEntity<RoomAllotmentStatusResponse> confirmLeft(@PathVariable UUID allotmentId) {
        UUID tenantId = userService.getLoggedInUserId();
        RoomAllotmentStatusResponse roomAllotmentStatusResponse = allotmentService.markTenantLeft(allotmentId, tenantId);
        return ResponseEntity.ok(roomAllotmentStatusResponse);
    }

    @PostMapping("/pay/{scheduleId}")
    public ResponseEntity<InstallmentResponse> recordPayment(
            @PathVariable UUID scheduleId,
            @Valid @RequestBody RecordPaymentRequest request) {
        return ResponseEntity.ok(paymentScheduleService.recordTenantPayment(
                scheduleId, request, userService.getLoginUser()));
    }
}
