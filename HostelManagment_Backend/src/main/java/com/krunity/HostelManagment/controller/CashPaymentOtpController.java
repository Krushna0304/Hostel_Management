package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.*;
import com.krunity.HostelManagment.service.CashPaymentOtpService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/cash-payment-otp")
public class CashPaymentOtpController {

    private final CashPaymentOtpService otpService;

    public CashPaymentOtpController(CashPaymentOtpService otpService) {
        this.otpService = otpService;
    }

    // ── Owner cash-payment settings ─────────────────────────────────────────
    @GetMapping("/settings")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<List<CashPaymentAllowDto>> getCashPaymentSettings() {
        return ResponseEntity.ok(otpService.getOwnerSettings());
    }

    @PutMapping("/settings")
    public ResponseEntity<CashPaymentAllowDto> updateCashPaymentSetting(
            @RequestBody UpdateSettingRequest request) {
        return ResponseEntity.ok(otpService.updateOwnerSetting(request.method(), request.isAllowed()));
    }

    @PostMapping("/send/{agreementId}")
    public ResponseEntity<?> sendOtp(@PathVariable String agreementId) {
        String message = otpService.generateAndSendOtp(agreementId);
        return ResponseEntity.ok(new OtpResponse(message));
    }
    
    @PostMapping("/send-installment/{scheduleId}")
    public ResponseEntity<?> sendInstallmentOtp(@PathVariable String scheduleId) {
        try {
            // Convert string to UUID if needed
            UUID scheduleUuid = UUID.fromString(scheduleId);
            String message = otpService.generateAndSendInstallmentOtp(scheduleUuid.toString());
            return ResponseEntity.ok(new OtpResponse(message));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(new OtpResponse("Invalid schedule ID format"));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(new OtpResponse("Failed to send OTP: " + e.getMessage()));
        }
    }
    
    @PostMapping("/send-other-charge/{chargeId}")
    public ResponseEntity<?> sendOtherChargeOtp(@PathVariable String chargeId) {
        try {
            String message = otpService.generateAndSendOtherChargeOtp(chargeId);
            return ResponseEntity.ok(new OtpResponse(message));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(new OtpResponse("Failed to send OTP: " + e.getMessage()));
        }
    }
    
    @PostMapping("/send-settlement/{settlementId}")
    public ResponseEntity<?> sendSettlementOtp(@PathVariable String settlementId) {
        try {
            UUID settlementUuid = UUID.fromString(settlementId);
            String message = otpService.generateAndSendSettlementOtp(settlementUuid.toString());
            return ResponseEntity.ok(new OtpResponse(message));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(new OtpResponse("Invalid settlement ID format"));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(new OtpResponse("Failed to send OTP: " + e.getMessage()));
        }
    }
    
    @PostMapping("/send-electricity/{billId}")
    public ResponseEntity<?> sendElectricityOtp(@PathVariable String billId) {
        try {
            String message = otpService.generateAndSendElectricityOtp(billId);
            return ResponseEntity.ok(new OtpResponse(message));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(new OtpResponse("Invalid bill ID format"));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(new OtpResponse("Failed to send OTP: " + e.getMessage()));
        }
    }
    
    @PostMapping("/verify")
    public ResponseEntity<?> verifyOtp(@RequestBody VerifyOtpRequest request) {
        boolean isValid = otpService.verifyOtp(request.agreementId(), request.otp());
        return ResponseEntity.ok(new VerificationResponse(isValid));
    }
}
