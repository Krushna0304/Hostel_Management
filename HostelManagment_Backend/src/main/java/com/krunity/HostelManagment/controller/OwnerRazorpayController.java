package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.util.ApplicationContext;
import com.krunity.HostelManagment.dto.RazorpayConfigRequest;
import com.krunity.HostelManagment.dto.RazorpayConfigResponse;
import com.krunity.HostelManagment.service.OwnerRazorpayService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

/**
 * Owner-only endpoints for managing Razorpay credentials.
 * Implements "Bring Your Own Razorpay" model.
 */
@Slf4j
@RestController
@RequestMapping("/owner/payment-settings")
@PreAuthorize("hasRole('OWNER')")
public class OwnerRazorpayController {

    public final OwnerRazorpayService razorpayService;

    public OwnerRazorpayController(OwnerRazorpayService razorpayService) {
        this.razorpayService = razorpayService;
    }
    /**
     * Get current Razorpay configuration
     */
    @GetMapping
    public ResponseEntity<RazorpayConfigResponse> getConfiguration() {
        UUID ownerId = ApplicationContext.getUser().getUserId();
        RazorpayConfigResponse config = razorpayService.getOwnerConfig(ownerId);
        return ResponseEntity.ok(config);
    }

    /**
     * Test Razorpay connection with provided credentials
     */
    @PostMapping("/test-connection")
    public ResponseEntity<?> testConnection(@Valid @RequestBody RazorpayConfigRequest request) {
        try {
            UUID ownerId = ApplicationContext.getUser().getUserId();
            RazorpayConfigResponse result = razorpayService.testConnection(ownerId, request, ApplicationContext.getUser());
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("Test connection failed", e);
            return ResponseEntity.badRequest().body(Map.of(
                "error", "Connection test failed",
                "message", e.getMessage()
            ));
        }
    }

    /**
     * Save and activate Razorpay payments
     */
    @PostMapping("/save-and-activate")
    public ResponseEntity<?> saveAndActivate(@Valid @RequestBody RazorpayConfigRequest request) {
        try {
            UUID ownerId = ApplicationContext.getUser().getUserId();
            RazorpayConfigResponse result = razorpayService.saveAndActivate(ownerId, request, ApplicationContext.getUser());
            return ResponseEntity.ok(result);
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of(
                "error", "Activation failed",
                "message", e.getMessage()
            ));
        } catch (Exception e) {
            log.error("Save and activate failed", e);
            return ResponseEntity.status(500).body(Map.of(
                "error", "Internal server error",
                "message", e.getMessage()
            ));
        }
    }

    /**
     * Deactivate payments
     */
    @PostMapping("/deactivate")
    public ResponseEntity<RazorpayConfigResponse> deactivate() {
        UUID ownerId = ApplicationContext.getUser().getUserId();
        RazorpayConfigResponse result = razorpayService.deactivate(ownerId);
        return ResponseEntity.ok(result);
    }

    /**
     * Check if payments are enabled
     */
    @GetMapping("/status")
    public ResponseEntity<Map<String, Boolean>> getMyStatus() {
        UUID ownerId = ApplicationContext.getUser().getUserId();
        boolean enabled = razorpayService.isPaymentsEnabled(ownerId);
        return ResponseEntity.ok(Map.of("paymentsEnabled", enabled));
    }
}
