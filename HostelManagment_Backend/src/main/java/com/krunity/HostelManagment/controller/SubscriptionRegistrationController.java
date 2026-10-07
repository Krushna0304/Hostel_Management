package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.OwnerRegistrationRequest;
import com.krunity.HostelManagment.dto.OwnerRegistrationResponse;
import com.krunity.HostelManagment.dto.AdminSubscriptionPlanDto;
import com.krunity.HostelManagment.model.SubscriptionPlanVersion;
import com.krunity.HostelManagment.service.SubscriptionService;
import com.krunity.HostelManagment.repository.SubscriptionPlanVersionRepository;
import com.krunity.HostelManagment.exception.NotFoundException;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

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
    private final SubscriptionPlanVersionRepository subscriptionPlanVersionRepository;

    public SubscriptionRegistrationController(
            SubscriptionService subscriptionService,
            SubscriptionPlanVersionRepository subscriptionPlanVersionRepository
    ) {
        this.subscriptionService = subscriptionService;
        this.subscriptionPlanVersionRepository = subscriptionPlanVersionRepository;
    }

    /**
     * Get all active subscription plans
     * GET /api/subscriptions/plans
     * Public endpoint - no authentication required
     * Used by landing page and registration page
     */
    @GetMapping("/plans")
    public ResponseEntity<Map<String, Object>> getSubscriptionPlans() {
        log.info("Fetching all active subscription plans");
        
        try {
            List<AdminSubscriptionPlanDto.PlanDetail> plans = subscriptionService.getActivePlans();
            
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("data", plans);
            result.put("count", plans.size());
            result.put("timestamp", LocalDateTime.now());
            
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("Failed to fetch subscription plans: {}", e.getMessage(), e);
            throw e;
        }
    }

    /**
     * Get all versions for a specific subscription plan
     * GET /api/subscriptions/plans/{planId}/versions
     * Public endpoint - no authentication required
     * Used by registration page to fetch plan versions
     */
    @GetMapping("/plans/{planId}/versions")
    public ResponseEntity<Map<String, Object>> getPlanVersions(
            @PathVariable UUID planId
    ) {
        log.info("Fetching versions for plan: {}", planId);
        
        try {
            List<SubscriptionPlanVersion> versions = subscriptionPlanVersionRepository.findByPlanPlanId(planId);
            
            if (versions.isEmpty()) {
                throw new NotFoundException("No versions found for plan: " + planId);
            }
            
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("data", versions);
            result.put("count", versions.size());
            result.put("timestamp", LocalDateTime.now());
            
            return ResponseEntity.ok(result);
        } catch (NotFoundException e) {
            log.warn("Plan versions not found: {}", e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("Failed to fetch plan versions: {}", e.getMessage(), e);
            throw e;
        }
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
