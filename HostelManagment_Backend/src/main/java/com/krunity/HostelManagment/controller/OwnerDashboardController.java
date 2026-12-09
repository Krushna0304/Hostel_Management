package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.OwnerDashboardDto;
import com.krunity.HostelManagment.service.OwnerDashboardService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

/** Owner-only read API for the business overview dashboard. */
@RestController
@RequestMapping("/owner/dashboard")
@PreAuthorize("hasRole('OWNER')")
public class OwnerDashboardController {
    private final OwnerDashboardService ownerDashboardService;

    public OwnerDashboardController(OwnerDashboardService ownerDashboardService) {
        this.ownerDashboardService = ownerDashboardService;
    }

    @GetMapping("/summary")
    public ResponseEntity<Map<String, Object>> getSummary(
            @RequestParam(required = false) UUID hostelId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        OwnerDashboardDto summary = ownerDashboardService.getSummary(hostelId, from, to,null);
        return ResponseEntity.ok(Map.of("success", true, "data", summary, "timestamp", Instant.now()));
    }
}
