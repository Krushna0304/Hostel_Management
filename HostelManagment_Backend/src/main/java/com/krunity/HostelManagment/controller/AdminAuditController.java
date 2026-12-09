package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.SecurityEventPage;
import com.krunity.HostelManagment.dto.SecurityEventDto;
import com.krunity.HostelManagment.service.SecurityAuditService;

import com.krunity.HostelManagment.util.DateUtilClass;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/admin/audit")
@PreAuthorize("hasRole('ADMIN')")
@CrossOrigin(origins = "${app.cors.allowed-origins}", allowCredentials = "true")
public class AdminAuditController {

    private final SecurityAuditService auditService;

    public AdminAuditController(SecurityAuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping("/security-events")
    public ResponseEntity<SecurityEventPage> listSecurityEvents(
            @RequestParam(required = false) @Size(max = 100) String query,
            @RequestParam(required = false) Boolean success,
            @RequestParam(required = false) @Size(max = 100) String eventType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "25") @Max(100) int size)
    {

        DateUtilClass.validateDateRange(from, to);
        var pageable = PageRequest.of(page,size,
                Sort.by(
                        Sort.Order.desc("createdAt"),
                        Sort.Order.desc("eventId")
                )
        );

        Page<SecurityEventDto> result = auditService.search(query, success, eventType, from, to, pageable);

        SecurityEventPage response = new SecurityEventPage(
                result.getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.hasNext(),
                result.hasPrevious()
        );

        return ResponseEntity.ok(response);
    }
}
