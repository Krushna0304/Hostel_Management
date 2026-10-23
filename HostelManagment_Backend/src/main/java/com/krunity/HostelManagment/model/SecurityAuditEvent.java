package com.krunity.HostelManagment.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/** Authentication activity record; deliberately excludes credentials and tokens. */
@Entity
@Table(name = "security_audit_events", indexes = {
        @Index(name = "idx_security_audit_created", columnList = "created_at"),
        @Index(name = "idx_security_audit_user_created", columnList = "user_id, created_at")
})
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class SecurityAuditEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID eventId;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "username", length = 100)
    private String username;

    @Column(name = "event_type", nullable = false, length = 40)
    private String eventType;

    @Column(name = "success", nullable = false)
    private boolean success;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "user_agent", length = 500)
    private String userAgent;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
