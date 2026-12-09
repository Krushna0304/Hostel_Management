package com.krunity.HostelManagment.model;

import com.krunity.HostelManagment.enums.*;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/** Durable intent record. Workers, rather than business transactions, perform provider I/O. */
@Entity
@Table(name = "notification_outbox", uniqueConstraints = @UniqueConstraint(name = "uk_notification_outbox_idempotency", columnNames = "idempotency_key"), indexes = @Index(name = "idx_notification_outbox_ready", columnList = "status,next_attempt_at"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class NotificationOutbox {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "outbox_id", updatable = false, nullable = false) private UUID outboxId;
    @Column(name = "idempotency_key", nullable = false, length = 160) private String idempotencyKey;
    @Column(name = "notification_type", nullable = false, length = 100) private String notificationType;
    @Enumerated(EnumType.STRING) @Column(name = "channel", nullable = false, length = 20) private NotificationChannel channel;
    @Column(name = "recipient_phone", nullable = false, length = 32) private String recipientPhone;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "template_id", nullable = false) private NotificationTemplate template;
    @Column(name = "variables_json", columnDefinition = "TEXT", nullable = false) @Builder.Default private String variablesJson = "{}";
    @Enumerated(EnumType.STRING) @Column(name = "status", nullable = false, length = 20) @Builder.Default private NotificationOutboxStatus status = NotificationOutboxStatus.PENDING;
    @Column(name = "attempt_count", nullable = false) @Builder.Default private int attemptCount = 0;
    @Column(name = "max_attempts", nullable = false) @Builder.Default private int maxAttempts = 3;
    @Column(name = "next_attempt_at", nullable = false) @Builder.Default private LocalDateTime nextAttemptAt = LocalDateTime.now();
    @Column(name = "last_error", length = 1000) private String lastError;
    @Column(name = "provider_reference", length = 160) private String providerReference;
    @Column(name = "submitted_at") private LocalDateTime submittedAt;
    @Column(name = "delivered_at") private LocalDateTime deliveredAt;
    @CreationTimestamp @Column(name = "created_at", nullable = false, updatable = false) private LocalDateTime createdAt;
    @UpdateTimestamp @Column(name = "updated_at", nullable = false) private LocalDateTime updatedAt;
}
