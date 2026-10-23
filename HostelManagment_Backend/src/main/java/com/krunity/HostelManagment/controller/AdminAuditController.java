package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.model.SecurityAuditEvent;
import com.krunity.HostelManagment.service.SecurityAuditService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/admin/audit")
@CrossOrigin(origins = "${app.cors.allowed-origins}", allowCredentials = "true")
public class AdminAuditController {
    private final SecurityAuditService auditService;

    public AdminAuditController(SecurityAuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping("/security-events")
    @PreAuthorize("hasRole('ADMIN')")
    public SecurityEventPage listSecurityEvents(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Boolean success,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        if (page < 0) throw new IllegalArgumentException("page must be zero or greater");
        int safeSize = Math.min(Math.max(size, 1), 100);
        if (from != null && to != null && !from.isBefore(to)) {
            throw new IllegalArgumentException("from must be earlier than to");
        }
        var result = auditService.search(query, success, eventType, from, to,
                PageRequest.of(page, safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));
        return new SecurityEventPage(result.getContent().stream().map(AdminAuditController::toDto).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages(),
                result.hasNext(), result.hasPrevious());
    }

    private static SecurityEventDto toDto(SecurityAuditEvent event) {
        return new SecurityEventDto(event.getEventId(), event.getUserId(), event.getUsername(), event.getEventType(),
                event.isSuccess(), event.getIpAddress(), event.getUserAgent(), event.getCreatedAt());
    }

    public record SecurityEventDto(UUID eventId, UUID userId, String username, String eventType,
                                   boolean success, String ipAddress, String userAgent, LocalDateTime createdAt) {}

    public record SecurityEventPage(java.util.List<SecurityEventDto> events, int currentPage, int pageSize,
                                    long totalElements, int totalPages, boolean hasNextPage,
                                    boolean hasPreviousPage) {}
}
