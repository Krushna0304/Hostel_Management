package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.*;
import com.krunity.HostelManagment.exception.MfaVerificationFailedException;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.service.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/mfa")
@CrossOrigin(origins = "${app.cors.allowed-origins}", allowCredentials = "true")
public class MfaController {

    private final MfaTotpService mfaTotpService;
    private final UserService userService;
    private final MfaSmsOtpService mfaSmsOtpService;
    private final MfaRecoveryCodeService mfaRecoveryCodeService;
    private final MfaDisableAttemptService mfaDisableAttemptService;
    private final MfaAuditService mfaAuditService;
    private final PasswordEncoder passwordEncoder;

    public MfaController(MfaTotpService mfaTotpService,
                         MfaSmsOtpService mfaSmsOtpService,
                         MfaRecoveryCodeService mfaRecoveryCodeService,
                         MfaDisableAttemptService mfaDisableAttemptService,
                         MfaAuditService mfaAuditService,
                         PasswordEncoder passwordEncoder,
                         UserService userService) {
        this.mfaTotpService = mfaTotpService;
        this.mfaSmsOtpService = mfaSmsOtpService;
        this.mfaRecoveryCodeService = mfaRecoveryCodeService;
        this.mfaDisableAttemptService = mfaDisableAttemptService;
        this.mfaAuditService = mfaAuditService;
        this.passwordEncoder = passwordEncoder;
        this.userService = userService;
    }

    /**
     * GET /api/mfa/status - Get MFA status for current user
     */
    @GetMapping("/status")
    public ResponseEntity<MfaStatusResponse> getMfaStatus(Authentication authentication) {
        User user = userService.getCurrentUser(authentication);
        
        MfaStatusResponse response = MfaStatusResponse.builder()
                .mfaEnabled(user.isMfaEnabled())
                .mfaMethod(user.getMfaMethod())
                .hasRecoveryCodes(mfaRecoveryCodeService.hasRecoveryCodes(user))
                .build();
        
        return ResponseEntity.ok(response);
    }

    /**
     * POST /api/mfa/totp/enroll/start - Start TOTP enrollment
     */
    @PostMapping("/totp/enroll/start")
    public ResponseEntity<MfaEnrollTotpResponse> startTotpEnrollment(Authentication authentication) {
        User user = userService.getCurrentUser(authentication);
        
        MfaEnrollTotpResponse response = mfaTotpService.generateEnrollmentData(user);
        return ResponseEntity.ok(response);
    }

    /**
     * POST /api/mfa/totp/enroll/confirm - Confirm TOTP enrollment
     */
    @PostMapping("/totp/enroll/confirm")
    public ResponseEntity<?> confirmTotpEnrollment(
            @RequestBody @Valid MfaVerifyTotpRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        
        User user = userService.getCurrentUser(authentication);
        mfaDisableAttemptService.ensureCanAttempt(user);
        try {
            // Verify and enable MFA
            mfaTotpService.verifyAndEnroll(user, request.getTotpCode());
            
            // Generate recovery codes
            List<String> codes = mfaRecoveryCodeService.generateRecoveryCodes(user);
            
            // Audit log
            mfaAuditService.logEvent(user, "TOTP_ENROLL", true, httpRequest);
            
            return ResponseEntity.ok(MfaRecoveryCodesResponse.builder()
                    .recoveryCodes(codes)
                    .build());
        } catch (MfaVerificationFailedException e) {
            mfaAuditService.logEvent(user, "TOTP_ENROLL", false, httpRequest);
            Map<String, Object> error = new java.util.LinkedHashMap<>();
            error.put("message", e.getMessage());
            if (e.getRetryAfterSeconds() != null) {
                error.put("retryAfterSeconds", e.getRetryAfterSeconds());
            }
            return ResponseEntity.badRequest().body(error);
        }
    }

    /**
     * POST /api/mfa/totp/disable - Disable TOTP MFA
     */
    @PostMapping("/totp/disable")
    public ResponseEntity<Map<String, String>> disableTotpMfa(
            @RequestBody @Valid MfaDisableRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        
        User user = userService.getCurrentUser(authentication);
        mfaDisableAttemptService.ensureCanAttempt(user);
        
        // Verify password
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            mfaAuditService.logEvent(user, "MFA_DISABLE", false, httpRequest);
            throw mfaDisableAttemptService.recordFailure(user);
        }
        
        try {
            // Verify TOTP or recovery code
            if (request.getTotpCode() != null && !request.getTotpCode().isBlank()) {
                if (!mfaTotpService.verifyTotp(user, request.getTotpCode())) {
                    throw new MfaVerificationFailedException("Invalid TOTP code");
                }
            } else if (request.getRecoveryCode() != null && !request.getRecoveryCode().isBlank()) {
                mfaRecoveryCodeService.verifyRecoveryCode(user, request.getRecoveryCode());
            } else {
                throw new MfaVerificationFailedException("TOTP code or recovery code required");
            }
            
        } catch (MfaVerificationFailedException e) {
            mfaAuditService.logEvent(user, "MFA_DISABLE", false, httpRequest);
            throw mfaDisableAttemptService.recordFailure(user);
        }

        mfaDisableAttemptService.clearFailures(user);
        mfaTotpService.disableMfaTotp(user);
        mfaRecoveryCodeService.deleteAllRecoveryCodes(user);
        mfaAuditService.logEvent(user, "MFA_DISABLE", true, httpRequest);
        return ResponseEntity.ok(Map.of("message", "MFA disabled"));
    }

    /**
     * POST /api/mfa/sms/send - Send SMS OTP (accessible with challenge token)
     */
    @PostMapping("/sms/send")
    public ResponseEntity<Map<String, String>> sendSmsOtp(Authentication authentication, HttpServletRequest httpRequest) {
        User user = userService.getCurrentUser(authentication);
        
        try {
            mfaSmsOtpService.generateAndSendSmsOtp(user);
            mfaAuditService.logEvent(user, "SMS_SEND", true, httpRequest);
            return ResponseEntity.ok(Map.of("message", "OTP sent to registered phone number"));
        } catch (Exception e) {
            mfaAuditService.logEvent(user, "SMS_SEND", false, httpRequest);
            throw e;
        }
    }

    /**
     * POST /api/mfa/verify - Verify TOTP or recovery code (accessible with challenge token)
     */
    @PostMapping("/verify")
    public ResponseEntity<LoginResponse> verifyMfa(
            @RequestBody @Valid MfaCompleteVerifyRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        
        User user = userService.getCurrentUser(authentication);
        
        try {
            // Verify TOTP or recovery code
            if (request.getTotpCode() != null && !request.getTotpCode().isBlank()) {
                if (!mfaTotpService.verifyTotp(user, request.getTotpCode())) {
                    throw new MfaVerificationFailedException("Invalid TOTP code");
                }
                mfaAuditService.logEvent(user, "TOTP_VERIFY", true, httpRequest);
            } else if (request.getRecoveryCode() != null && !request.getRecoveryCode().isBlank()) {
                mfaRecoveryCodeService.verifyRecoveryCode(user, request.getRecoveryCode());
                mfaAuditService.logEvent(user, "RECOVERY_USE", true, httpRequest);
            } else {
                throw new MfaVerificationFailedException("TOTP code or recovery code required");
            }
            
            // Generate full access token
            return ResponseEntity.ok(userService.generateLoginResponse(user));
        } catch (MfaVerificationFailedException e) {
            String eventType = request.getTotpCode() != null ? "TOTP_VERIFY" : "RECOVERY_USE";
            mfaAuditService.logEvent(user, eventType, false, httpRequest);
            throw e;
        }
    }

    /**
     * POST /api/mfa/sms/verify - Verify SMS OTP (accessible with challenge token)
     */
    @PostMapping("/sms/verify")
    public ResponseEntity<LoginResponse> verifySmsOtp(
            @RequestBody @Valid MfaVerifySmsRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        
        User user = userService.getCurrentUser(authentication);
        
        try {
            mfaSmsOtpService.verifySmsOtp(user, request.getOtpCode());
            mfaAuditService.logEvent(user, "SMS_VERIFY", true, httpRequest);
            
            // Generate full access token
            return ResponseEntity.ok(userService.generateLoginResponse(user));
        } catch (MfaVerificationFailedException e) {
            mfaAuditService.logEvent(user, "SMS_VERIFY", false, httpRequest);
            throw e;
        }
    }

    /**
     * POST /api/mfa/recovery-codes/generate - Generate new recovery codes
     */
    @PostMapping("/recovery-codes/generate")
    public ResponseEntity<MfaRecoveryCodesResponse> generateRecoveryCodes(
            Authentication authentication,
            HttpServletRequest httpRequest) {
        User user = userService.getCurrentUser(authentication);
        
        if (!user.isMfaEnabled()) {
            throw new MfaVerificationFailedException("MFA is not enabled");
        }
        
        List<String> codes = mfaRecoveryCodeService.regenerateRecoveryCodes(user);
        
        // Audit log
        mfaAuditService.logEvent(user, "RECOVERY_REGENERATE", true, httpRequest);
        
        return ResponseEntity.ok(MfaRecoveryCodesResponse.builder()
                .recoveryCodes(codes)
                .build());
    }
}
