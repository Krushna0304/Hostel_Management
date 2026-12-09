package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.Mapper.NotificationTemplateMapper;
import com.krunity.HostelManagment.dto.*;
import com.krunity.HostelManagment.enums.*;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.service.EventMasterService;
import com.krunity.HostelManagment.service.NotificationManagementService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Admin-only control plane. Secret material is deliberately not exposed here. */
@RestController
@RequestMapping("/admin/notification-management")
@CrossOrigin(origins = "${app.cors.allowed-origins}", allowCredentials = "true")
@PreAuthorize("hasRole('ADMIN')")
public class AdminNotificationManagementController {
    private final NotificationManagementService managementService;
    private final EventMasterService eventMasterService;

    public AdminNotificationManagementController(NotificationManagementService managementService,
                                                 EventMasterService eventMasterService) {
        this.managementService = managementService;
        this.eventMasterService = eventMasterService;
    }

    @GetMapping("/events")
    public List<EventMaster> events() {
        return eventMasterService.events();
    }
    @PostMapping("/events")
    @ResponseStatus(HttpStatus.CREATED)
    public EventMaster createEvent(@Valid @RequestBody CreateEventRequest request, Authentication authentication) {
        return eventMasterService.createEvent(request.eventName(), authentication.getName());
    }

    @GetMapping("/settings") public NotificationGlobalSettings settings() { return managementService.getSettings(); }
    @GetMapping("/provider-status") public java.util.Map<String, Boolean> providerStatus() {
        return managementService.whatsappProviderStatus();
    }
    @PutMapping("/settings") public NotificationGlobalSettings updateSettings(@Valid @RequestBody SettingsRequest request, Authentication authentication) {
        return managementService.updateSettings(request.smsEnabled(), request.whatsappEnabled(),
                request.emailEnabled(), authentication.getName());
    }
    @GetMapping("/policies") public List<NotificationTypeChannelPolicy> policies() { return managementService.policies(); }
    @PutMapping("/policies") public NotificationTypeChannelPolicy upsertPolicy(@Valid @RequestBody PolicyRequest request) {
        String eventName = eventMasterService.requireActiveEvent(request.notificationType());
        return managementService.upsertPolicy(eventName, request.channel(), request.enabled(),
                request.deliveryMode(), request.priority(), request.maxAttempts(), request.templateKey());
    }

    @GetMapping("/templates") public List<NotificationTemplate> templates() {
        List<NotificationTemplate> temp =  managementService.templates();
        return temp;
    }
    
    @PostMapping("/templates") @ResponseStatus(HttpStatus.CREATED)
    public NotificationTemplate createTemplate(@Valid @RequestBody TemplateRequest request, Authentication authentication) {
        String eventName = eventMasterService.requireActiveEvent(request.notificationType());
        NotificationTemplate template = NotificationTemplateMapper.toTemplate(request);
        template.setNotificationType(eventName);
        return managementService.saveTemplate(template, authentication.getName());
    }
    @PutMapping("/templates/{templateId}")
    public NotificationTemplate updateTemplate(@PathVariable java.util.UUID templateId, @Valid @RequestBody TemplateRequest request, Authentication authentication) {
        return managementService.createNextVersion(templateId, NotificationTemplateMapper.toTemplate(request), authentication.getName());
    }
    @PostMapping("/templates/{templateId}/sync")
    public NotificationTemplate syncTemplate(@PathVariable java.util.UUID templateId) {
        return managementService.syncWhatsappTemplateStatus(templateId);
    }
    @PostMapping("/templates/{templateId}/test")
    public TemplateTestStarted testTemplate(@PathVariable UUID templateId,
                                            @Valid @RequestBody TemplateTestRequest request) {
        UUID testId = managementService.enqueueTemplateTest(
                templateId, request.recipientPhone(), request.variables());
        return new TemplateTestStarted(testId, "PENDING");
    }
    @GetMapping("/templates/test/{testId}")
    public NotificationManagementService.TemplateTestStatus templateTestStatus(@PathVariable UUID testId) {
        return managementService.templateTestStatus(testId);
    }
    @PutMapping("/templates/{templateId}/event")
    public NotificationTemplate assignImportedTemplateEvent(
            @PathVariable java.util.UUID templateId, @Valid @RequestBody TemplateEventRequest request,
            Authentication authentication) {
        String eventName = eventMasterService.requireActiveEvent(request.notificationType());
        return managementService.assignImportedWhatsappTemplateEvent(
                templateId, eventName, authentication.getName());
    }
    @PostMapping("/templates/sync-provider")
    public NotificationManagementService.WhatsappProviderSyncResult syncTemplatesWithProvider() {
        return managementService.syncWhatsappTemplatesFromProvider();
    }
    @PostMapping("/templates/sync-all")
    public java.util.Map<String, Integer> syncAllTemplates() {
        java.util.List<java.util.UUID> whatsappTemplateIds = managementService.templates().stream()
                .filter(template -> template.getChannel() == NotificationChannel.WHATSAPP)
                .map(NotificationTemplate::getTemplateId)
                .toList();
        int synchronizedCount = managementService.syncWhatsappTemplateStatuses(whatsappTemplateIds);
        return java.util.Map.of("total", whatsappTemplateIds.size(), "synchronized", synchronizedCount);
    }
    @GetMapping("/outbox/summary") public OutboxSummary outboxSummary() {
        return managementService.getSummary();
    }
}
