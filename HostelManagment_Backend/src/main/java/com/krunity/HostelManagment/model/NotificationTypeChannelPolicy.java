package com.krunity.HostelManagment.model;

import com.krunity.HostelManagment.enums.*;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "notification_type_channel_policies", uniqueConstraints = @UniqueConstraint(name = "uk_notification_type_channel", columnNames = {"notification_type", "channel"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class NotificationTypeChannelPolicy {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "policy_id", updatable = false, nullable = false)
    private UUID policyId;

    @Column(name = "notification_type", nullable = false, length = 100)
    private String notificationType;

    @Column(name = "template_key", length = 100)
    private String templateKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 20)
    private NotificationChannel channel;

    @Column(name = "enabled", nullable = false)
    @Builder.Default private boolean enabled = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_mode", nullable = false, length = 32)
    @Builder.Default private NotificationDeliveryMode deliveryMode = NotificationDeliveryMode.SINGLE_CHANNEL;

    @Column(name = "priority", nullable = false)
    @Builder.Default private int priority = 1;

    @Column(name = "max_attempts", nullable = false)
    @Builder.Default private int maxAttempts = 3;

    @CreationTimestamp @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    @UpdateTimestamp @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
