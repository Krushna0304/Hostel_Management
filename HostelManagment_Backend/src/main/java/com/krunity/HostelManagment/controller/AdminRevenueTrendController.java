package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.AdminRevenueTrendDto.RevenueTrendResponse;
import com.krunity.HostelManagment.service.AdminRevenueTrendService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/admin/revenue-trend")
@CrossOrigin(origins = "${app.cors.allowed-origins}", allowCredentials = "true")
@Slf4j
public class AdminRevenueTrendController {

    private final AdminRevenueTrendService revenueTrendService;

    public AdminRevenueTrendController(AdminRevenueTrendService revenueTrendService) {
        this.revenueTrendService = revenueTrendService;
    }

    /**
     * Get revenue growth trend data.
     * GET /admin/revenue-trend/trend?dateFrom=2025-01-01&dateTo=2025-01-31&groupBy=DAILY&comparisonType=PREVIOUS_PERIOD
     */
    @GetMapping("/trend")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getRevenueTrend(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(defaultValue = "DAILY") String groupBy,
            @RequestParam(defaultValue = "PREVIOUS_PERIOD") String comparisonType) {
        try {
            RevenueTrendResponse data = revenueTrendService.getRevenueTrend(
                    dateFrom, dateTo, groupBy, comparisonType);
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", true);
            response.put("data", data);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        } catch (Exception e) {
            log.error("Error fetching revenue trend", e);
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "Internal server error"));
        }
    }
}
