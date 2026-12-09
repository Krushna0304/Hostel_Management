package com.krunity.HostelManagment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krunity.HostelManagment.config.Msg91Config;
import com.krunity.HostelManagment.enums.NotificationChannel;
import com.krunity.HostelManagment.enums.NotificationTemplateApprovalStatus;
import com.krunity.HostelManagment.model.NotificationTemplate;
import com.krunity.HostelManagment.repository.NotificationTemplateRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NotificationManagementServiceProviderSyncTest {
    @Test
    void importsProviderTemplatesUpdatesMatchesAndMarksMissingTemplates() {
        NotificationTemplate existing = NotificationTemplate.builder()
                .templateKey("EXISTING")
                .notificationType("AGREEMENT_CREATED")
                .channel(NotificationChannel.WHATSAPP)
                .locale("en")
                .version(1)
                .body("Existing body")
                .allowedVariables("[]")
                .providerTemplateId("EXISTING")
                .approvalStatus(NotificationTemplateApprovalStatus.PENDING_APPROVAL)
                .build();
        NotificationTemplate missing = NotificationTemplate.builder()
                .templateKey("LOCAL_ONLY")
                .notificationType("AGREEMENT_CREATED")
                .channel(NotificationChannel.WHATSAPP)
                .locale("en")
                .version(1)
                .body("Local body")
                .allowedVariables("[]")
                .providerTemplateId("LOCAL_ONLY")
                .approvalStatus(NotificationTemplateApprovalStatus.APPROVED)
                .build();
        List<NotificationTemplate> localTemplates = new ArrayList<>(List.of(existing, missing));
        NotificationTemplateRepository templateRepository = (NotificationTemplateRepository) Proxy.newProxyInstance(
                NotificationTemplateRepository.class.getClassLoader(),
                new Class<?>[]{NotificationTemplateRepository.class},
                (proxy, method, arguments) -> switch (method.getName()) {
                    case "findAll" -> localTemplates;
                    case "save" -> arguments[0];
                    case "saveAll" -> arguments[0];
                    case "toString" -> "In-memory notification template repository";
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == arguments[0];
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        List<Msg91NotificationProvider.ProviderWhatsappTemplate> providerTemplates = List.of(
                new Msg91NotificationProvider.ProviderWhatsappTemplate(
                        "EXISTING", "en", "APPROVED", "UTILITY", "",
                        List.of(), null, null, null, null, null),
                new Msg91NotificationProvider.ProviderWhatsappTemplate(
                        "IMPORTED", "en", "APPROVED", "UTILITY", "Hello {var1}",
                        List.of("var1"), null, null, null, null, null));
        Msg91NotificationProvider provider = new Msg91NotificationProvider(
                new Msg91Config(),
                RestClient.builder(),
                new ObjectMapper()) {
            @Override
            public List<Msg91NotificationProvider.ProviderWhatsappTemplate> getWhatsappTemplatesFromProvider() {
                return providerTemplates;
            }
        };

        NotificationManagementService service = new NotificationManagementService(
                null,
                null,
                templateRepository,
                null,
                new ObjectMapper(),
                provider);

        NotificationManagementService.WhatsappProviderSyncResult result =
                service.syncWhatsappTemplatesFromProvider();

        assertEquals(2, result.providerTemplates());
        assertEquals(1, result.imported());
        assertEquals(1, result.updated());
        assertEquals(1, result.markedNotPresent());
        assertEquals(NotificationTemplateApprovalStatus.APPROVED, existing.getApprovalStatus());
        assertEquals("MSG91", existing.getApprovedBy());
        assertEquals("APPROVED", existing.getProviderStatus());
        assertEquals(NotificationTemplateApprovalStatus.NOT_PRESENT, missing.getApprovalStatus());
        assertEquals("NOT_PRESENT", missing.getProviderStatus());
    }
}
