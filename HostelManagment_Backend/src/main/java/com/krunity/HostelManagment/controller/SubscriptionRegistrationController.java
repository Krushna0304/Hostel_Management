package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.OwnerRegistrationRequest;
import com.krunity.HostelManagment.dto.OwnerRegistrationResponse;
import com.krunity.HostelManagment.service.SubscriptionService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Subscription Registration Controller
 * Public endpoints for owner registration with subscription
 * No authentication required
 */
@RestController
@RequestMapping("/api/subscriptions")
@Slf4j
@CrossOrigin(origins = "${app.cors.allowed-origins}", allowCredentials = "true")
public class SubscriptionRegistrationController {

    private final SubscriptionService subscriptionService;

    public SubscriptionRegistrationController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    /**
     * Register new owner with subscription
     * POST /api/subscriptions/register
     * Public endpoint - no authentication required
     * 
     * Note: @Transactional boundary is in the service layer (SubscriptionService.registerOwnerWithSubscription)
     */
    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(
            @Valid @RequestBody OwnerRegistrationRequest request
    ) {
        log.info("Owner registration request - username: {}, versionId: {}, billingCycle: {}", 
                 request.getUsername(), request.getVersionId(), request.getBillingCycle());

        try {
            OwnerRegistrationResponse response = subscriptionService.registerOwnerWithSubscription(request);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("data", response);
            result.put("timestamp", LocalDateTime.now());

            log.info("Owner registration successful - userId: {}, username: {}, subscriptionStatus: {}", 
                     response.getUserId(), response.getUsername(), response.getSubscriptionStatus());

            return ResponseEntity.status(201).body(result);
        } catch (Exception e) {
            log.error("Owner registration failed: {}", e.getMessage(), e);
            throw e;
        }
    }
}
