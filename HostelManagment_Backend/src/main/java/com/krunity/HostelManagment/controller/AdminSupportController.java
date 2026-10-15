package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.SupportTicketDto.AssignmentRequest;
import com.krunity.HostelManagment.dto.SupportTicketDto.ReplyRequest;
import com.krunity.HostelManagment.dto.SupportTicketDto.UpdateTicketRequest;
import com.krunity.HostelManagment.enums.SupportRequesterType;
import com.krunity.HostelManagment.enums.SupportTicketCategory;
import com.krunity.HostelManagment.enums.SupportTicketPriority;
import com.krunity.HostelManagment.enums.SupportTicketStatus;
import com.krunity.HostelManagment.service.SupportTicketService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Platform-wide support queue and moderation controls. */
@RestController
@RequestMapping("/admin/support")
@PreAuthorize("hasRole('ADMIN')")
public class AdminSupportController {

    private final SupportTicketService supportTicketService;

    public AdminSupportController(SupportTicketService supportTicketService) {
        this.supportTicketService = supportTicketService;
    }

    @GetMapping("/tickets")
    public ResponseEntity<?> listTickets(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) SupportTicketStatus status,
            @RequestParam(required = false) SupportTicketPriority priority,
            @RequestParam(required = false) SupportTicketCategory category,
            @RequestParam(required = false) SupportRequesterType requesterType,
            @RequestParam(required = false) UUID assignedAdminId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(success(supportTicketService.getAdminTickets(search, status, priority, category, requesterType, assignedAdminId, page, size)));
    }

    @GetMapping("/tickets/{ticketId}")
    public ResponseEntity<?> getTicket(@PathVariable UUID ticketId) {
        return ResponseEntity.ok(success(supportTicketService.getAdminTicket(ticketId)));
    }

    @PostMapping("/tickets/{ticketId}/assign")
    public ResponseEntity<?> assign(@PathVariable UUID ticketId, @RequestBody AssignmentRequest request) {
        return ResponseEntity.ok(success(supportTicketService.assignTicket(ticketId, request)));
    }

    @PostMapping("/tickets/{ticketId}/replies")
    public ResponseEntity<?> reply(@PathVariable UUID ticketId, @Valid @RequestBody ReplyRequest request) {
        return ResponseEntity.ok(success(supportTicketService.replyAsAdmin(ticketId, request)));
    }

    @PostMapping("/tickets/{ticketId}/update")
    public ResponseEntity<?> update(@PathVariable UUID ticketId, @Valid @RequestBody UpdateTicketRequest request) {
        return ResponseEntity.ok(success(supportTicketService.updateAdminTicket(ticketId, request)));
    }

    @GetMapping("/metrics")
    public ResponseEntity<?> metrics() {
        return ResponseEntity.ok(success(supportTicketService.getMetrics()));
    }

    @GetMapping("/agents")
    public ResponseEntity<?> agents() {
        return ResponseEntity.ok(success(supportTicketService.getAssignableAdmins()));
    }

    private Map<String, Object> success(Object data) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("data", data);
        response.put("timestamp", LocalDateTime.now());
        return response;
    }
}
