package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.CashPaymentAllowDto;
import com.krunity.HostelManagment.dto.OtpResponse;
import com.krunity.HostelManagment.dto.UpdateSettingRequest;
import com.krunity.HostelManagment.dto.VerificationResponse;
import com.krunity.HostelManagment.dto.VerifyOtpRequest;
import com.krunity.HostelManagment.service.CashPaymentOtpService;
import com.krunity.HostelManagment.service.CashPaymentSettingsService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/cash-payment-otp")
public class CashPaymentOtpController {

    private final CashPaymentOtpService otpService;
    private final CashPaymentSettingsService cashPaymentSettingsService;

    // ── Owner cash-payment settings ─────────────────────────────────────────
    @GetMapping("/settings")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<List<CashPaymentAllowDto>> getCashPaymentSettings() {
        return ResponseEntity.ok(cashPaymentSettingsService.getOwnerSettings());
    }

    @PutMapping("/settings")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<CashPaymentAllowDto> updateCashPaymentSetting(
            @RequestBody @Valid UpdateSettingRequest request) {
        return ResponseEntity.ok(cashPaymentSettingsService.updateOwnerSetting(request.method(), request.isAllowed()));
    }

    @PostMapping("/send-agreement/{agreementId}")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<OtpResponse> sendAgreementOtp(@PathVariable @NotBlank @Size(min = 24, max = 24) String agreementId) {
        String message = otpService.generateAndSendAgreementOtp(agreementId);
        return ResponseEntity.ok(new OtpResponse(message));
    }

    @PostMapping("/send-installment/{scheduleId}")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<OtpResponse> sendInstallmentOtp(@PathVariable @NotBlank @Size(min = 36 , max = 36) String scheduleId) {
            String message = otpService.generateAndSendInstallmentOtp(scheduleId);
            return ResponseEntity.ok(new OtpResponse(message));
    }

    @PostMapping("/send-other-charge/{chargeId}")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<OtpResponse> sendOtherChargeOtp(@PathVariable @NotBlank @Size(min = 36 , max = 36) String chargeId) {
            String message = otpService.generateAndSendOtherChargeOtp(chargeId);
            return ResponseEntity.ok(new OtpResponse(message));
    }

    @PostMapping("/send-settlement/{settlementId}")
    @PreAuthorize("hasRole('TENANT') or hasRole('OWNER')")
    public ResponseEntity<OtpResponse> sendSettlementOtp(@PathVariable @NotBlank @Size(min = 36 , max = 36) String settlementId) {
            String message = otpService.generateAndSendSettlementOtp(settlementId);
            return ResponseEntity.ok(new OtpResponse(message));
    }

    @PostMapping("/send-electricity/{billId}")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<OtpResponse> sendElectricityOtp(@PathVariable @NotBlank @Size(min = 36 , max = 36) String billId) {
            String message = otpService.generateAndSendElectricityOtp(billId);
            return ResponseEntity.ok(new OtpResponse(message));
    }

    @PostMapping("/verify")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<VerificationResponse> verifyOtp(@RequestBody @Valid VerifyOtpRequest request) {
        boolean isValid = otpService.verifyAgreementOtp(request.agreementId(), request.otp());
        return ResponseEntity.ok(new VerificationResponse(isValid));
    }
}
