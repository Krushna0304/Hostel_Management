package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.OtherChargePaymentRequest;
import com.krunity.HostelManagment.dto.OtherChargeResponse;
import com.krunity.HostelManagment.service.OtherChargePaymentService;
import com.krunity.HostelManagment.service.OtherChargeService;
import com.krunity.HostelManagment.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

//Tenant Specific endpoint get charge , pay charge ,pay in installments
@RestController
@RequiredArgsConstructor 
@RequestMapping("/tenant/other-charges")
@PreAuthorize("hasRole('TENANT')")
class TenantOtherChargeController {

    private final UserService userService;
    private final OtherChargeService otherChargeService;
    private final OtherChargePaymentService otherChargePaymentService;


    @GetMapping
    public ResponseEntity<List<OtherChargeResponse>> getMyCharges() {
        UUID tenantId = userService.getLoggedInUserId();
        List<OtherChargeResponse> charges = otherChargeService.getChargesByTenant(tenantId);
        return ResponseEntity.ok(charges);
    }

//   Pay other charge (supports both online and cash payment with OTP)
    @PostMapping("/pay/{chargeId}")
    public ResponseEntity<?> payOtherCharge(
            @PathVariable UUID chargeId,
            @Valid @RequestBody OtherChargePaymentRequest request) {

           UUID tenantId = userService.getLoggedInUserId();
           return ResponseEntity.ok(otherChargePaymentService.payOtherCharge(request, tenantId,chargeId));
    }

//  Pay other charge installment (supports both online and cash payment with OTP)
    @PostMapping("/pay-installment/{installmentId}")
    public ResponseEntity<?> payOtherChargeInstallment(
            @PathVariable UUID installmentId,
            @Valid @RequestBody OtherChargePaymentRequest request) {
        UUID tenantId = userService.getLoggedInUserId();
        return ResponseEntity.ok(otherChargePaymentService.payOtherChargeInstallment(installmentId, request,tenantId));
    }
}
