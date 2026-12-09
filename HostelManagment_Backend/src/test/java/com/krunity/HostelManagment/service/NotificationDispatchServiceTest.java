package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.enums.NotificationChannel;
import com.krunity.HostelManagment.enums.NotificationOutboxStatus;
import com.krunity.HostelManagment.model.NotificationOutbox;
import com.krunity.HostelManagment.repository.NotificationOutboxRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NotificationDispatchServiceTest {
    @Test
    void keepsTestMessageSubmittedUntilDeliveryWebhookConfirmsIt() {
        NotificationOutboxRepository repository = mock(NotificationOutboxRepository.class);
        NotificationManagementService managementService = mock(NotificationManagementService.class);
        NotificationProvider provider = mock(NotificationProvider.class);
        NotificationOutbox outbox = testOutbox();
        when(repository.findTop50ByStatusInAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(
                anyList(), any(LocalDateTime.class))).thenReturn(List.of(outbox));
        when(provider.supports(NotificationChannel.WHATSAPP)).thenReturn(true);
        when(managementService.orderedValues(any(), anyString())).thenReturn(List.of("Ada"));
        when(provider.send(NotificationChannel.WHATSAPP, null, "919876543210", List.of("Ada")))
                .thenReturn(new ProviderSubmission("msg91-ref"));

        new NotificationDispatchService(repository, managementService, List.of(provider))
                .dispatchReadyNotifications();

        assertEquals(NotificationOutboxStatus.SUBMITTED, outbox.getStatus());
        org.junit.jupiter.api.Assertions.assertEquals("msg91-ref", outbox.getProviderReference());
    }

    @Test
    void failsTestMessageWhenProviderCannotReturnDeliveryReference() {
        NotificationOutboxRepository repository = mock(NotificationOutboxRepository.class);
        NotificationManagementService managementService = mock(NotificationManagementService.class);
        NotificationProvider provider = mock(NotificationProvider.class);
        NotificationOutbox outbox = testOutbox();
        when(repository.findTop50ByStatusInAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(
                anyList(), any(LocalDateTime.class))).thenReturn(List.of(outbox));
        when(provider.supports(NotificationChannel.WHATSAPP)).thenReturn(true);
        when(managementService.orderedValues(any(), anyString())).thenReturn(List.of("Ada"));
        when(provider.send(NotificationChannel.WHATSAPP, null, "919876543210", List.of("Ada")))
                .thenReturn(new ProviderSubmission(null));

        new NotificationDispatchService(repository, managementService, List.of(provider))
                .dispatchReadyNotifications();

        assertEquals(NotificationOutboxStatus.FAILED, outbox.getStatus());
    }

    private NotificationOutbox testOutbox() {
        return NotificationOutbox.builder()
                .notificationType("TEMPLATE_TEST")
                .channel(NotificationChannel.WHATSAPP)
                .recipientPhone("919876543210")
                .variablesJson("{\"name\":\"Ada\"}")
                .maxAttempts(1)
                .nextAttemptAt(LocalDateTime.now())
                .build();
    }
}
