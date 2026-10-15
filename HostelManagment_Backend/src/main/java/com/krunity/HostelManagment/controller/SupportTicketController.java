package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.SupportTicketDto.CreateExternalRequest;
import com.krunity.HostelManagment.dto.SupportTicketDto.CreateTicketRequest;
import com.krunity.HostelManagment.dto.SupportTicketDto.ReplyRequest;
import com.krunity.HostelManagment.service.SupportTicketService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Customer and verified-public support endpoints. */
@RestController
@RequestMapping("/api/support")
@Slf4j
public class SupportTicketController {

    private final SupportTicketService supportTicketService;

    public SupportTicketController(SupportTicketService supportTicketService) {
        this.supportTicketService = supportTicketService;
    }

    @PostMapping("/tickets")
    @PreAuthorize("hasRole('OWNER') or hasRole('TENANT')")
    public ResponseEntity<?> createTicket(@Valid @RequestBody CreateTicketRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(success(supportTicketService.createAuthenticatedTicket(request)));
    }

    @GetMapping("/tickets")
    @PreAuthorize("hasRole('OWNER') or hasRole('TENANT')")
    public ResponseEntity<?> getMyTickets(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(success(supportTicketService.getMyTickets(page, size)));
    }

    @GetMapping("/tickets/{ticketId}")
    @PreAuthorize("hasRole('OWNER') or hasRole('TENANT')")
    public ResponseEntity<?> getMyTicket(@PathVariable UUID ticketId) {
        return ResponseEntity.ok(success(supportTicketService.getMyTicket(ticketId)));
    }

    @PostMapping("/tickets/{ticketId}/replies")
    @PreAuthorize("hasRole('OWNER') or hasRole('TENANT')")
    public ResponseEntity<?> replyToTicket(@PathVariable UUID ticketId, @Valid @RequestBody ReplyRequest request) {
        return ResponseEntity.ok(success(supportTicketService.replyAsRequester(ticketId, request)));
    }

    @PostMapping("/external/requests")
    public ResponseEntity<?> submitExternalRequest(@Valid @RequestBody CreateExternalRequest request) {
        supportTicketService.submitExternalRequest(request);
        return ResponseEntity.accepted().body(Map.of(
                "success", true,
                "message", "If the email address can receive support requests, we sent a verification link.",
                "timestamp", LocalDateTime.now()));
    }

    @PostMapping("/external/verify")
    public ResponseEntity<?> verifyExternalRequest(@RequestParam String token) {
        return ResponseEntity.ok(success(supportTicketService.verifyExternalRequest(token)));
    }

    @GetMapping("/external/tickets/{ticketId}")
    public ResponseEntity<?> getExternalTicket(@PathVariable UUID ticketId,
                                                @RequestHeader("X-Support-Access-Token") String accessToken) {
        return ResponseEntity.ok(success(supportTicketService.getExternalTicket(ticketId, accessToken)));
    }

    @PostMapping("/external/tickets/{ticketId}/replies")
    public ResponseEntity<?> replyExternalTicket(@PathVariable UUID ticketId,
                                                  @RequestHeader("X-Support-Access-Token") String accessToken,
                                                  @Valid @RequestBody ReplyRequest request) {
        return ResponseEntity.ok(success(supportTicketService.replyAsExternalRequester(ticketId, accessToken, request)));
    }

    private Map<String, Object> success(Object data) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("data", data);
        response.put("timestamp", LocalDateTime.now());
        return response;
    }
}
