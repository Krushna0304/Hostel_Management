package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.ResetPasswordRequest;
import com.krunity.HostelManagment.dto.SuccessResponse;
import com.krunity.HostelManagment.dto.ValidationResponse;
import com.krunity.HostelManagment.service.PasswordResetService;
import com.krunity.HostelManagment.dto.TokenResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/password-reset")
public class PasswordResetController {

    public final PasswordResetService passwordResetService;

    public PasswordResetController(PasswordResetService passwordResetService) {
        this.passwordResetService = passwordResetService;
    }
    
    @PostMapping("/generate/{userId}")
    public ResponseEntity<?> generateResetToken(@PathVariable UUID userId) {
        String token = passwordResetService.generatePasswordResetToken(userId);
        TokenResponse response = new TokenResponse();
        return ResponseEntity.ok(response);
    }
    
    @PostMapping("/reset")
    public ResponseEntity<?> resetPassword(@RequestBody ResetPasswordRequest request) {
        passwordResetService.resetPassword(request.getToken(), request.getNewPassword());
        return ResponseEntity.ok(new SuccessResponse("Password reset successfully"));
    }
    
    @GetMapping("/validate/{token}")
    public ResponseEntity<?> validateToken(@PathVariable String token) {
        boolean isValid = passwordResetService.validateToken(token);
        return ResponseEntity.ok(new ValidationResponse(isValid));
    }
}

