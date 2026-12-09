package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.enums.NotificationOutboxStatus;
import com.krunity.HostelManagment.model.NotificationOutbox;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

import java.util.Optional;
import java.util.UUID;
import java.time.LocalDateTime;
import java.util.List;

public interface NotificationOutboxRepository extends JpaRepository<NotificationOutbox, UUID> {
    Optional<NotificationOutbox> findByIdempotencyKey(String idempotencyKey);
    Optional<NotificationOutbox> findByProviderReference(String providerReference);
    boolean existsByTemplate_TemplateId(UUID templateId);
    long countByStatus(NotificationOutboxStatus status);
    @EntityGraph(attributePaths = "template")
    List<NotificationOutbox> findTop50ByStatusInAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(
            List<NotificationOutboxStatus> statuses, LocalDateTime now);
}
