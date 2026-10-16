package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.AdminReportDto.*;
import com.krunity.HostelManagment.service.AdminReportService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Admin Report Controller
 * Handles revenue, payment, collection, user, settlement, and agreement reports
 */
@RestController
@RequestMapping("/admin/reports")
@CrossOrigin(origins = "${app.cors.allowed-origins}", allowCredentials = "true")
@Slf4j
public class AdminReportController {

    private final AdminReportService adminReportService;

    public AdminReportController(AdminReportService adminReportService) {
        this.adminReportService = adminReportService;
    }

    /**
     * Get revenue report
     * GET /admin/reports/revenue-report?dateFrom=2024-01-01&dateTo=2024-12-31&groupBy=MONTHLY&ownerId=
     */
    @GetMapping("/revenue-report")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getRevenueReport(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(required = false, defaultValue = "MONTHLY") String groupBy,
            @RequestParam(required = false) UUID ownerId
    ) {
        try {
            RevenueReportResponse result = adminReportService.getRevenueReport(
                    dateFrom, dateTo, groupBy, ownerId
            );

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", true);
            response.put("data", result);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error generating revenue report", e);
            return ResponseEntity.status(500).body(
                    Map.of("success", false, "message", e.getMessage())
            );
        }
    }

    /**
     * Get payment report
     * GET /admin/reports/payment-report?dateFrom=2024-01-01&dateTo=2024-12-31&status=&mode=
     */
    @GetMapping("/payment-report")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getPaymentReport(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String mode
    ) {
        try {
            PaymentReportResponse result = adminReportService.getPaymentReport(
                    dateFrom, dateTo, status, mode
            );

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", true);
            response.put("data", result);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error generating payment report", e);
            return ResponseEntity.status(500).body(
                    Map.of("success", false, "message", e.getMessage())
            );
        }
    }

    /**
     * Get collection report
     * GET /admin/reports/collection-report?dateFrom=2024-01-01&dateTo=2024-12-31&ownerId=
     */
    @GetMapping("/collection-report")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getCollectionReport(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(required = false) UUID ownerId
    ) {
        try {
            CollectionReportResponse result = adminReportService.getCollectionReport(
                    dateFrom, dateTo, ownerId
            );

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", true);
            response.put("data", result);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error generating collection report", e);
            return ResponseEntity.status(500).body(
                    Map.of("success", false, "message", e.getMessage())
            );
        }
    }

    /**
     * Get user report
     * GET /admin/reports/user-report?dateFrom=2024-01-01&dateTo=2024-12-31
     */
    @GetMapping("/user-report")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getUserReport(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo
    ) {
        try {
            UserReportResponse result = adminReportService.getUserReport(dateFrom, dateTo);

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", true);
            response.put("data", result);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error generating user report", e);
            return ResponseEntity.status(500).body(
                    Map.of("success", false, "message", e.getMessage())
            );
        }
    }

    /**
     * Get settlement report
     * GET /admin/reports/settlement-report?dateFrom=2024-01-01&dateTo=2024-12-31
     */
    @GetMapping("/settlement-report")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getSettlementReport(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo
    ) {
        try {
            SettlementReportResponse result = adminReportService.getSettlementReport(
                    dateFrom, dateTo
            );

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", true);
            response.put("data", result);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error generating settlement report", e);
            return ResponseEntity.status(500).body(
                    Map.of("success", false, "message", e.getMessage())
            );
        }
    }

    /**
     * Get agreement report
     * GET /admin/reports/agreement-report?dateFrom=2024-01-01&dateTo=2024-12-31
     */
    @GetMapping("/agreement-report")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getAgreementReport(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo
    ) {
        try {
            AgreementReportResponse result = adminReportService.getAgreementReport(
                    dateFrom, dateTo
            );

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", true);
            response.put("data", result);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error generating agreement report", e);
            return ResponseEntity.status(500).body(
                    Map.of("success", false, "message", e.getMessage())
            );
        }
    }

    /**
     * Export report
     * POST /admin/reports/export
     */
    @PostMapping("/export")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> exportReport(@RequestBody ExportReportRequest request) {
        try {
            ExportReportResponse result = adminReportService.exportReport(request);

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", result.getSuccess());
            response.put("data", result);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error exporting report", e);
            return ResponseEntity.status(500).body(
                    Map.of("success", false, "message", e.getMessage())
            );
        }
    }

    /**
     * Health check
     */
    @GetMapping("/health")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> health() {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("status", "UP");
        response.put("module", "ADMIN_REPORTS");
        response.put("timestamp", java.time.LocalDateTime.now());
        return ResponseEntity.ok(response);
    }
}
