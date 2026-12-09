package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.McpOverrideRequest;
import com.krunity.HostelManagment.dto.RazorpayConfigResponse;
import com.krunity.HostelManagment.service.McpRazorpayService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/mcp/payment-monitoring")
@PreAuthorize("hasRole('MCP') or hasRole('ADMIN')")
public class McpRazorpayController {

    private final McpRazorpayService mcpService;

    public  McpRazorpayController(McpRazorpayService mcpService) {
        this.mcpService = mcpService;
    }


    /**
     * Get all owner Razorpay configurations
     */
    @GetMapping("/configurations")
    public ResponseEntity<List<RazorpayConfigResponse>> getAllConfigurations() {
        List<RazorpayConfigResponse> configs = mcpService.getAllConfigurations();
        return ResponseEntity.ok(configs);
    }

    /**
     * Get configuration for specific owner
     */
    @GetMapping("/configurations/{ownerId}")
    public ResponseEntity<RazorpayConfigResponse> getOwnerConfiguration(@PathVariable UUID ownerId) {
        RazorpayConfigResponse config = mcpService.getOwnerConfiguration(ownerId);
        return ResponseEntity.ok(config);
    }

    /**
     * Enable/Disable payments for an owner (MCP override)
     */
    @PostMapping("/configurations/{ownerId}/override")
    public ResponseEntity<RazorpayConfigResponse> mcpOverride(
            @PathVariable UUID ownerId,
            @Valid @RequestBody McpOverrideRequest request) {
        

        RazorpayConfigResponse result = mcpService.mcpOverride(ownerId, request);
        return ResponseEntity.ok(result);
    }

    /**
     * Force re-verification for an owner
     */
    @PostMapping("/configurations/{ownerId}/force-reverify")
    public ResponseEntity<RazorpayConfigResponse> forceReVerification(@PathVariable UUID ownerId) {
        RazorpayConfigResponse result = mcpService.forceReVerification(ownerId);
        return ResponseEntity.ok(result);
    }

    /**
     * Get MCP dashboard statistics
     */
    @GetMapping("/statistics")
    public ResponseEntity<McpRazorpayService.McpStatistics> getStatistics() {
        McpRazorpayService.McpStatistics stats = mcpService.getStatistics();
        return ResponseEntity.ok(stats);
    }
}
