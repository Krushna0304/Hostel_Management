package com.krunity.HostelManagment.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/** Singleton platform policy. Provider secrets intentionally do not belong here. */
@Entity
@Table(name = "notification_global_settings")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class NotificationGlobalSettings {
    @Id
    @Column(name = "settings_id", nullable = false, updatable = false)
    @Builder.Default
    private Integer settingsId = 1;

    @Column(name = "sms_enabled", nullable = false)
    @Builder.Default private boolean smsEnabled = false;

    @Column(name = "email_enabled", nullable = false, columnDefinition = "boolean default false")
    @Builder.Default private boolean emailEnabled = false;

    @Column(name = "whatsapp_enabled", nullable = false)
    @Builder.Default private boolean whatsappEnabled = false;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
