package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.enums.NotificationChannel;
import com.krunity.HostelManagment.model.NotificationTemplate;
import org.junit.jupiter.api.Test;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import org.mockito.ArgumentCaptor;

class EmailNotificationProviderTest {
    @Test
    void usesTheConfiguredEmailSubjectInsteadOfTheGeneratedTemplateKey() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        EmailNotificationProvider provider = new EmailNotificationProvider(mailSender);
        NotificationTemplate template = NotificationTemplate.builder()
                .templateKey("AGREEMENT_CREATED_EMAIL_en_subject_hash")
                .providerTemplateId("Your agreement is ready")
                .body("Hello {tenantName}")
                .build();

        provider.send(NotificationChannel.EMAIL, template, "tenant@example.com", List.of("Tenant"));

        ArgumentCaptor<SimpleMailMessage> messageCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(messageCaptor.capture());
        assertEquals("Your agreement is ready", messageCaptor.getValue().getSubject());
        assertEquals("Hello Tenant", messageCaptor.getValue().getText());
    }
}
