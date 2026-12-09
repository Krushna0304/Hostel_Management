package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.enums.NotificationOutboxStatus;
import com.krunity.HostelManagment.model.NotificationOutbox;
import com.krunity.HostelManagment.repository.NotificationOutboxRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** Background delivery worker. External MSG91 calls are intentionally outside business transactions. */
@Service
public class NotificationDispatchService {
    private final NotificationOutboxRepository repository;
    private final NotificationManagementService managementService;
    private final List<NotificationProvider> providers;

    public NotificationDispatchService(NotificationOutboxRepository repository,
                                       NotificationManagementService managementService,
                                       List<NotificationProvider> providers) {
        this.repository = repository;
        this.managementService = managementService;
        this.providers = providers;
    }

    @Scheduled(fixedDelayString = "${app.notifications.dispatch-delay-ms:15000}")
    public void dispatchReadyNotifications() {
        List<NotificationOutbox> ready = repository.findTop50ByStatusInAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(
                List.of(NotificationOutboxStatus.PENDING, NotificationOutboxStatus.FAILED), LocalDateTime.now());
        ready.forEach(this::dispatch);
    }

    @Transactional
    protected void dispatch(NotificationOutbox outbox) {
        if (outbox.getAttemptCount() >= outbox.getMaxAttempts()) return;
        outbox.setStatus(NotificationOutboxStatus.PROCESSING);
        outbox.setAttemptCount(outbox.getAttemptCount() + 1);
        repository.save(outbox);
        try {
            NotificationProvider provider = providers.stream()
                    .filter(candidate -> candidate.supports(outbox.getChannel()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("No provider configured for " + outbox.getChannel()));
            ProviderSubmission submission = provider.send(outbox.getChannel(), outbox.getTemplate(), outbox.getRecipientPhone(), managementService.orderedValues(outbox.getTemplate(), outbox.getVariablesJson()));
            outbox.setProviderReference(submission.providerReference());
            if ("TEMPLATE_TEST".equals(outbox.getNotificationType())
                    && (submission.providerReference() == null || submission.providerReference().isBlank())) {
                outbox.setStatus(NotificationOutboxStatus.FAILED);
                outbox.setLastError("MSG91 did not return a delivery reference; delivery cannot be confirmed.");
            } else {
                outbox.setSubmittedAt(LocalDateTime.now());
                outbox.setStatus(NotificationOutboxStatus.SUBMITTED);
                outbox.setLastError(null);
            }
        } catch (Exception exception) {
            outbox.setLastError(exception.getMessage());
            outbox.setStatus(NotificationOutboxStatus.FAILED);
            outbox.setNextAttemptAt(LocalDateTime.now().plusMinutes(Math.min(30, outbox.getAttemptCount() * 5L)));
            if (outbox.getAttemptCount() >= outbox.getMaxAttempts()) {
                managementService.enqueuePrimaryWithFallback(outbox);
            }
        }
        repository.save(outbox);
    }
}
