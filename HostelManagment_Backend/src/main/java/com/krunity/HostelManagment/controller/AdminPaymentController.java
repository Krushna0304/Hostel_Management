package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.AdminPaymentDto.PaymentFilter;
import com.krunity.HostelManagment.dto.AdminPaymentDto.ReviewRequest;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.service.AdminPaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Admin financial-operations API. It exposes records and reviews, not raw gateway credentials. */
@RestController
@RequestMapping("/admin/payments")
@PreAuthorize("hasRole('ADMIN')")
public class AdminPaymentController {

    private final AdminPaymentService adminPaymentService;

    public AdminPaymentController(AdminPaymentService adminPaymentService) {
        this.adminPaymentService = adminPaymentService;
    }

    @GetMapping
    public ResponseEntity<?> payments(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String scope,
            @RequestParam(required = false) String paymentType,
            @RequestParam(required = false) String paymentStatus,
            @RequestParam(required = false) String reviewStatus,
            @RequestParam(required = false) UUID ownerId,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        try {
            return ok(adminPaymentService.getPayments(filter(search, scope, paymentType, paymentStatus, reviewStatus, ownerId, fromDate, toDate, page, size)));
        } catch (IllegalArgumentException exception) {
            return badRequest(exception.getMessage());
        }
    }

    @GetMapping("/summary")
    public ResponseEntity<?> summary(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String scope,
            @RequestParam(required = false) String paymentType,
            @RequestParam(required = false) String paymentStatus,
            @RequestParam(required = false) String reviewStatus,
            @RequestParam(required = false) UUID ownerId,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate) {
        return ok(adminPaymentService.getSummary(filter(search, scope, paymentType, paymentStatus, reviewStatus, ownerId, fromDate, toDate, 0, 100)));
    }

    @GetMapping("/gateway-health")
    public ResponseEntity<?> gatewayHealth() {
        return ok(adminPaymentService.getOwnerGatewayHealth());
    }

    @GetMapping("/owners")
    public ResponseEntity<?> owners() {
        return ok(adminPaymentService.getOwnerOptions());
    }

    @GetMapping("/{sourceType}/{sourceId}")
    public ResponseEntity<?> payment(@PathVariable String sourceType, @PathVariable UUID sourceId) {
        try {
            return ok(adminPaymentService.getPayment(sourceType, sourceId));
        } catch (NotFoundException exception) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("success", false, "message", exception.getMessage()));
        }
    }

    @PostMapping("/{sourceType}/{sourceId}/review")
    public ResponseEntity<?> review(@PathVariable String sourceType, @PathVariable UUID sourceId,
                                    @Valid @RequestBody ReviewRequest request) {
        try {
            return ok(adminPaymentService.reviewPayment(sourceType, sourceId, request));
        } catch (NotFoundException exception) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("success", false, "message", exception.getMessage()));
        } catch (IllegalArgumentException exception) {
            return badRequest(exception.getMessage());
        }
    }

    private PaymentFilter filter(String search, String scope, String paymentType, String paymentStatus, String reviewStatus,
                                 UUID ownerId, LocalDate fromDate, LocalDate toDate, Integer page, Integer size) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("The start date cannot be after the end date");
        }
        return PaymentFilter.builder().search(search).scope(scope).paymentType(paymentType).paymentStatus(paymentStatus)
                .reviewStatus(reviewStatus).ownerId(ownerId).fromDate(fromDate).toDate(toDate).pageNumber(page).pageSize(size).build();
    }

    private ResponseEntity<?> ok(Object data) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("data", data);
        response.put("timestamp", LocalDateTime.now());
        return ResponseEntity.ok(response);
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("success", false, "message", message));
    }
}
