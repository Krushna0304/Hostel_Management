package com.krunity.HostelManagment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krunity.HostelManagment.enums.NotificationChannel;
import com.krunity.HostelManagment.enums.NotificationTemplateApprovalStatus;
import com.krunity.HostelManagment.enums.NotificationVariableType;
import com.krunity.HostelManagment.model.NotificationGlobalSettings;
import com.krunity.HostelManagment.model.NotificationOutbox;
import com.krunity.HostelManagment.model.NotificationTemplate;
import com.krunity.HostelManagment.model.NotificationTypeChannelPolicy;
import com.krunity.HostelManagment.repository.NotificationGlobalSettingsRepository;
import com.krunity.HostelManagment.repository.NotificationOutboxRepository;
import com.krunity.HostelManagment.repository.NotificationTemplateRepository;
import com.krunity.HostelManagment.repository.NotificationTypeChannelPolicyRepository;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationManagementServiceRoutingTest {
    @Test
    void enqueuesApprovedTemplateTestFromBodyPlaceholders() {
        NotificationTemplateRepository templateRepository = mock(NotificationTemplateRepository.class);
        NotificationOutboxRepository outboxRepository = mock(NotificationOutboxRepository.class);
        Msg91NotificationProvider provider = mock(Msg91NotificationProvider.class);
        UUID templateId = UUID.randomUUID();
        NotificationTemplate template = NotificationTemplate.builder()
                .templateId(templateId)
                .notificationType("RENT_REMINDER")
                .channel(NotificationChannel.WHATSAPP)
                .approvalStatus(NotificationTemplateApprovalStatus.APPROVED)
                .body("Hi {tenantName}")
                .allowedVariables("[\"tenantName\"]")
                .build();
        when(templateRepository.findById(templateId)).thenReturn(Optional.of(template));
        when(provider.isWhatsappTemplateCreationConfigured()).thenReturn(true);
        when(outboxRepository.save(any(NotificationOutbox.class))).thenAnswer(invocation -> {
            NotificationOutbox outbox = invocation.getArgument(0);
            outbox.setOutboxId(UUID.randomUUID());
            return outbox;
        });

        NotificationManagementService service = new NotificationManagementService(
                null, null, templateRepository, outboxRepository, new ObjectMapper(), provider);

        assertThrows(IllegalArgumentException.class, () -> service.enqueueTemplateTest(
                templateId, "+91 98765-43210",
                Map.of("tenantName", "Krushna", "unexpected", "value")));
        UUID testId = service.enqueueTemplateTest(
                templateId, "+91 98765-43210", Map.of("tenantName", "Krushna"));

        org.mockito.ArgumentCaptor<NotificationOutbox> outboxCaptor =
                org.mockito.ArgumentCaptor.forClass(NotificationOutbox.class);
        verify(outboxRepository).save(outboxCaptor.capture());
        NotificationOutbox queued = outboxCaptor.getValue();
        assertEquals(testId, queued.getOutboxId());
        assertEquals("TEMPLATE_TEST", queued.getNotificationType());
        assertEquals("919876543210", queued.getRecipientPhone());
        assertEquals(1, queued.getMaxAttempts());
        assertEquals("{\"tenantName\":\"Krushna\"}", queued.getVariablesJson());
    }

    @Test
    void refusesToQueueTestSendsForUnapprovedTemplates() {
        NotificationTemplateRepository templateRepository = mock(NotificationTemplateRepository.class);
        Msg91NotificationProvider provider = mock(Msg91NotificationProvider.class);
        UUID templateId = UUID.randomUUID();
        NotificationTemplate template = NotificationTemplate.builder()
                .templateId(templateId)
                .channel(NotificationChannel.WHATSAPP)
                .approvalStatus(NotificationTemplateApprovalStatus.PENDING_APPROVAL)
                .body("Hi {tenantName}")
                .allowedVariables("[\"tenantName\"]")
                .build();
        when(templateRepository.findById(templateId)).thenReturn(Optional.of(template));

        NotificationManagementService service = new NotificationManagementService(
                null, null, templateRepository, mock(NotificationOutboxRepository.class),
                new ObjectMapper(), provider);

        assertThrows(IllegalStateException.class, () -> service.enqueueTemplateTest(
                templateId, "+919876543210", Map.of("tenantName", "Krushna")));
    }

    @Test
    void createsReadableTemplateKeysAndVersionsOnTheServer() {
        NotificationTemplateRepository templateRepository = mock(NotificationTemplateRepository.class);
        NotificationTemplate candidate = NotificationTemplate.builder()
                .templateKey("ADMIN_ENTERED_KEY")
                .notificationType(" rent_reminder ")
                .channel(NotificationChannel.SMS)
                .locale("en")
                .version(88)
                .body("Rent due")
                .allowedVariables("[]")
                .providerTemplateId("Flow-123")
                .build();
        when(templateRepository.findFirstByTemplateKeyAndChannelOrderByVersionDesc(any(), eq(NotificationChannel.SMS)))
                .thenReturn(Optional.empty());
        when(templateRepository.save(candidate)).thenReturn(candidate);

        NotificationManagementService service = new NotificationManagementService(
                null, null, templateRepository, null, new ObjectMapper(), null);

        NotificationTemplate saved = service.saveTemplate(candidate, "admin");

        assertEquals("RENT_REMINDER", saved.getNotificationType());
        assertEquals(1, saved.getVersion());
        org.junit.jupiter.api.Assertions.assertTrue(saved.getTemplateKey().startsWith("RENT_REMINDER_SMS_en_flow-123_"));
    }

    @Test
    void normalizesMsg91NumberedPlaceholdersBeforeTemplateValidation() {
        NotificationTemplateRepository templateRepository = mock(NotificationTemplateRepository.class);
        NotificationTemplate candidate = NotificationTemplate.builder()
                .notificationType("RENT_REMINDER")
                .channel(NotificationChannel.SMS)
                .locale("en")
                .body("Hello {{{1}}}, your amount is {{2}}")
                .allowedVariables("[\"var1\",\"var2\"]")
                .providerTemplateId("Flow-123")
                .build();
        when(templateRepository.findFirstByTemplateKeyAndChannelOrderByVersionDesc(any(), eq(NotificationChannel.SMS)))
                .thenReturn(Optional.empty());
        when(templateRepository.save(candidate)).thenReturn(candidate);

        NotificationManagementService service = new NotificationManagementService(
                null, null, templateRepository, null, new ObjectMapper(), null);

        NotificationTemplate saved = service.saveTemplate(candidate, "admin");

        assertEquals("Hello {var1}, your amount is {var2}", saved.getBody());
    }

    @Test
    void rejectsNumberedPlaceholdersWhenVariableTypeIsName() {
        NotificationTemplateRepository templateRepository = mock(NotificationTemplateRepository.class);
        NotificationTemplate candidate = NotificationTemplate.builder()
                .notificationType("RENT_REMINDER")
                .channel(NotificationChannel.WHATSAPP)
                .variableType(NotificationVariableType.NAME)
                .locale("en")
                .body("Hello {{1}}")
                .allowedVariables("[\"var1\"]")
                .providerTemplateId("Flow-123")
                .build();
        when(templateRepository.findFirstByTemplateKeyAndChannelOrderByVersionDesc(any(), eq(NotificationChannel.WHATSAPP)))
                .thenReturn(Optional.empty());

        NotificationManagementService service = new NotificationManagementService(
                null, null, templateRepository, null, new ObjectMapper(), null);

        assertThrows(IllegalArgumentException.class, () -> service.saveTemplate(candidate, "admin"));
    }

    @Test
    void rejectsGapsInNumberedWhatsappPlaceholders() {
        NotificationTemplateRepository templateRepository = mock(NotificationTemplateRepository.class);
        NotificationTemplate candidate = NotificationTemplate.builder()
                .notificationType("RENT_REMINDER")
                .channel(NotificationChannel.WHATSAPP)
                .variableType(NotificationVariableType.NUMBER)
                .locale("en")
                .body("Hello {{1}}, amount {{3}}")
                .allowedVariables("[\"var1\",\"var3\"]")
                .providerTemplateId("Flow-123")
                .build();
        when(templateRepository.findFirstByTemplateKeyAndChannelOrderByVersionDesc(any(), eq(NotificationChannel.WHATSAPP)))
                .thenReturn(Optional.empty());

        NotificationManagementService service = new NotificationManagementService(
                null, null, templateRepository, null, new ObjectMapper(), null);

        assertThrows(IllegalArgumentException.class, () -> service.saveTemplate(candidate, "admin"));
    }

    @Test
    void acceptsNumberedWhatsappPlaceholdersAndNormalizesThemForStorage() {
        NotificationTemplateRepository templateRepository = mock(NotificationTemplateRepository.class);
        Msg91NotificationProvider provider = mock(Msg91NotificationProvider.class);
        NotificationTemplate candidate = NotificationTemplate.builder()
                .notificationType("RENT_REMINDER")
                .channel(NotificationChannel.WHATSAPP)
                .variableType(NotificationVariableType.NUMBER)
                .locale("en")
                .body("Hello {{1}}, amount {{2}}")
                .allowedVariables("[\"var1\",\"var2\"]")
                .providerTemplateId("RENT_REMINDER")
                .build();
        when(templateRepository.findFirstByTemplateKeyAndChannelOrderByVersionDesc(any(), eq(NotificationChannel.WHATSAPP)))
                .thenReturn(Optional.empty());
        when(templateRepository.save(candidate)).thenReturn(candidate);
        when(provider.createWhatsappTemplate(candidate)).thenReturn(new ProviderSubmission("provider-request"));

        NotificationManagementService service = new NotificationManagementService(
                null, null, templateRepository, null, new ObjectMapper(), provider);

        NotificationTemplate saved = service.saveTemplate(candidate, "admin");

        assertEquals("Hello {var1}, amount {var2}", saved.getBody());
        assertEquals(NotificationTemplateApprovalStatus.PENDING_APPROVAL, saved.getApprovalStatus());
        verify(provider).createWhatsappTemplate(candidate);
    }

    @Test
    void enqueueUsesTheTemplateKeySelectedByTheEventChannelPolicy() {
        NotificationGlobalSettingsRepository settingsRepository = mock(NotificationGlobalSettingsRepository.class);
        NotificationTypeChannelPolicyRepository policyRepository = mock(NotificationTypeChannelPolicyRepository.class);
        NotificationTemplateRepository templateRepository = mock(NotificationTemplateRepository.class);
        NotificationOutboxRepository outboxRepository = mock(NotificationOutboxRepository.class);
        NotificationTemplate selectedTemplate = NotificationTemplate.builder()
                .templateId(UUID.randomUUID())
                .templateKey("RENT_REMINDER_PROVIDER_A")
                .notificationType("RENT_REMINDER")
                .channel(NotificationChannel.SMS)
                .locale("en")
                .version(2)
                .approvalStatus(NotificationTemplateApprovalStatus.APPROVED)
                .body("Rent due")
                .allowedVariables("[]")
                .build();

        when(settingsRepository.findById(1)).thenReturn(Optional.of(
                NotificationGlobalSettings.builder().smsEnabled(true).build()));
        when(outboxRepository.findByIdempotencyKey("rent-1")).thenReturn(Optional.empty());
        when(policyRepository.findByNotificationTypeAndChannel("RENT_REMINDER", NotificationChannel.SMS))
                .thenReturn(Optional.of(NotificationTypeChannelPolicy.builder()
                        .notificationType("RENT_REMINDER")
                        .channel(NotificationChannel.SMS)
                        .templateKey("RENT_REMINDER_PROVIDER_A")
                        .enabled(true)
                        .maxAttempts(3)
                        .build()));
        when(templateRepository
                .findFirstByTemplateKeyAndNotificationTypeAndChannelAndApprovalStatusOrderByVersionDesc(
                        "RENT_REMINDER_PROVIDER_A", "RENT_REMINDER", NotificationChannel.SMS,
                        NotificationTemplateApprovalStatus.APPROVED))
                .thenReturn(Optional.of(selectedTemplate));
        when(outboxRepository.save(any(NotificationOutbox.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        NotificationManagementService service = new NotificationManagementService(
                settingsRepository, policyRepository, templateRepository, outboxRepository,
                new ObjectMapper(), null);

        NotificationOutbox queued = service.enqueue(
                "RENT_REMINDER", NotificationChannel.SMS, "+15555550123", Map.of(), "rent-1");

        assertSame(selectedTemplate, queued.getTemplate());
        assertEquals("RENT_REMINDER", queued.getNotificationType());
        verify(templateRepository)
                .findFirstByTemplateKeyAndNotificationTypeAndChannelAndApprovalStatusOrderByVersionDesc(
                        "RENT_REMINDER_PROVIDER_A", "RENT_REMINDER", NotificationChannel.SMS,
                        NotificationTemplateApprovalStatus.APPROVED);
    }

    @Test
    void mappingAnImportedTemplateAssignsItsBusinessEventWithoutChangingItsGeneratedKey() {
        NotificationTemplateRepository templateRepository = mock(NotificationTemplateRepository.class);
        NotificationOutboxRepository outboxRepository = mock(NotificationOutboxRepository.class);
        NotificationTemplate imported = NotificationTemplate.builder()
                .templateId(UUID.randomUUID())
                .templateKey("MSG91_rent_reminder_en")
                .notificationType("MSG91_IMPORTED")
                .channel(NotificationChannel.WHATSAPP)
                .locale("en")
                .version(1)
                .body("Rent due")
                .allowedVariables("[]")
                .build();
        when(templateRepository.findById(imported.getTemplateId())).thenReturn(Optional.of(imported));
        when(outboxRepository.existsByTemplate_TemplateId(imported.getTemplateId())).thenReturn(false);
        when(templateRepository.save(imported)).thenReturn(imported);

        NotificationManagementService service = new NotificationManagementService(
                null, null, templateRepository, outboxRepository, new ObjectMapper(), null);

        NotificationTemplate mapped = service.assignImportedWhatsappTemplateEvent(
                imported.getTemplateId(), "RENT_REMINDER", "admin");

        assertEquals("RENT_REMINDER", mapped.getNotificationType());
        assertEquals("admin", mapped.getUpdatedBy());
        assertEquals("MSG91_rent_reminder_en", mapped.getTemplateKey());
    }

}
