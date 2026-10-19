package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.AdminDashboardDto;
import com.krunity.HostelManagment.dto.UserResponse;
import com.krunity.HostelManagment.service.AdminAnalyticsService;
import com.krunity.HostelManagment.service.UserService;
import com.krunity.HostelManagment.util.SecurityUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.LinkedHashMap;

/**
 * Admin Dashboard Controller
 * Handles admin dashboard and system-wide operations
 */
@RestController
@RequestMapping("/admin")
@CrossOrigin(origins = "${app.cors.allowed-origins}", allowCredentials = "true")
@Slf4j
public class AdminDashboardController {

    private final AdminAnalyticsService analyticsService;
    private final UserService userService;

    public AdminDashboardController(AdminAnalyticsService analyticsService, UserService userService) {
        this.analyticsService = analyticsService;
        this.userService = userService;
    }

    /**
     * Get comprehensive admin dashboard with all KPIs, alerts, and analytics
     * @return Complete dashboard data
     */
    @GetMapping("/dashboard")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getDashboard() {
        try {
            AdminDashboardDto dashboard = analyticsService.generateDashboard();
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", true);
            response.put("data", dashboard);
            response.put("timestamp", java.time.LocalDateTime.now());
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error generating dashboard", e);
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", "Failed to generate dashboard");
            error.put("error", e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }

    /**
     * Get admin dashboard metrics (KPIs) - lightweight endpoint for metrics only
     * @return Dashboard metrics
     */
    @GetMapping("/dashboard/metrics")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getDashboardMetrics() {
        try {
            AdminDashboardDto dashboard = analyticsService.generateDashboard();
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", true);
            response.put("data", dashboard.getMetrics());
            response.put("timestamp", java.time.LocalDateTime.now());
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error fetching metrics", e);
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", "Failed to fetch metrics");
            return ResponseEntity.status(500).body(error);
        }
    }

    /**
     * Get admin profile information
     * @return Admin user profile
     */
    @GetMapping("/profile")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getAdminProfile() {
        try {
            String username = SecurityUtils.getCurrentUsername();
            UserResponse user = userService.getUser(username);
            
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", true);
            response.put("data", user);
            response.put("timestamp", java.time.LocalDateTime.now());
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error fetching admin profile", e);
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("success", false);
            error.put("message", "Failed to fetch admin profile");
            return ResponseEntity.status(500).body(error);
        }
    }

    /**
     * Health check for admin module
     * @return Health status
     */
    @GetMapping("/health")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> health() {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("status", "UP");
        response.put("module", "ADMIN_DASHBOARD");
        response.put("timestamp", java.time.LocalDateTime.now());
        return ResponseEntity.ok(response);
    }
}
