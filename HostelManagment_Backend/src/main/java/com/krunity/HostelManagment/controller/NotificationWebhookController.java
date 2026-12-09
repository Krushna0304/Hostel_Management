package com.krunity.HostelManagment.controller;


import com.krunity.HostelManagment.dto.ProviderDeliveryCallback;
import com.krunity.HostelManagment.dto.ProviderTemplateCallback;
import com.krunity.HostelManagment.service.NotificationManagementService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;
import java.util.Map;

/** Receives a provider delivery callback; no user authentication is accepted here. */
@RestController
@RequestMapping("/api/v1/webhooks/notifications")
public class NotificationWebhookController {
    private final NotificationManagementService notificationManagementService;
    private final String webhookSecret;

    public NotificationWebhookController(NotificationManagementService notificationManagementService,
                                         @Value("${app.notifications.webhook-secret:}") String webhookSecret) {
        this.notificationManagementService = notificationManagementService;
        this.webhookSecret = webhookSecret;
    }

    @PostMapping("/msg91")
    public ResponseEntity<Map<String, Boolean>> msg91(@RequestHeader(value = "X-Notification-Webhook-Secret", required = false) String providedSecret,
                                                       @RequestBody ProviderDeliveryCallback callback) {
        if (webhookSecret.isBlank() || !webhookSecret.equals(providedSecret))
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        String status = callback.status() == null ? "" : callback.status().toUpperCase(Locale.ROOT);
        boolean delivered = status.equals("DELIVERED") || status.equals("READ");
        boolean terminalFailure = status.equals("FAILED") || status.equals("UNDELIVERED") || status.equals("REJECTED");
        if (!delivered && !terminalFailure) return ResponseEntity.accepted().body(Map.of("accepted", true));
        boolean updated = notificationManagementService.recordDelivery(callback.providerReference(), delivered, callback.failureReason());
        return ResponseEntity.ok(Map.of("updated", updated));
    }

    @PostMapping("/msg91/template-status")
    public ResponseEntity<Map<String, Boolean>> msg91TemplateStatus(
            @RequestHeader(value = "X-Notification-Webhook-Secret", required = false) String providedSecret,
            @RequestBody ProviderTemplateCallback callback) {
        if (webhookSecret.isBlank() || !webhookSecret.equals(providedSecret)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        boolean updated = notificationManagementService.recordWhatsappTemplateStatus(
                callback.templateName(),
                callback.status(),
                callback.reason());
        return ResponseEntity.ok(Map.of("updated", updated));
    }
}
