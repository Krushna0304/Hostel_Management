package com.krunity.HostelManagment.model;

import com.krunity.HostelManagment.enums.*;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/** A versioned template. Provider mapping fields are immutable once approved. */
@Entity
@Table(name = "notification_templates", uniqueConstraints = @UniqueConstraint(name = "uk_notification_template_version", columnNames = {"template_key", "channel", "version"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class NotificationTemplate {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "template_id", updatable = false, nullable = false)
    private UUID templateId;
    @Column(name = "template_key", nullable = false, length = 100)
    private String templateKey;
    @Column(name = "notification_type", nullable = false, length = 100)
    private String notificationType;
    @Enumerated(EnumType.STRING) @Column(name = "channel", nullable = false, length = 20)
    private NotificationChannel channel;
    @Enumerated(EnumType.STRING) @Column(name = "variable_type", nullable = false, length = 16)
    @Builder.Default private NotificationVariableType variableType = NotificationVariableType.NUMBER;
    @Column(name = "locale", nullable = false, length = 16) @Builder.Default private String locale = "en";
    @Column(name = "version", nullable = false) @Builder.Default private int version = 1;
    @Enumerated(EnumType.STRING) @Column(name = "approval_status", nullable = false, length = 32)
    @Builder.Default private NotificationTemplateApprovalStatus approvalStatus = NotificationTemplateApprovalStatus.DRAFT;
    @Column(name = "body", columnDefinition = "TEXT", nullable = false) private String body;
    @Column(name = "allowed_variables", columnDefinition = "TEXT", nullable = false) @Builder.Default private String allowedVariables = "[]";
    @Column(name = "provider_template_id", length = 150) private String providerTemplateId;
    @Column(name = "dlt_entity_id", length = 64) private String dltEntityId;
    @Column(name = "dlt_header_id", length = 64) private String dltHeaderId;
    @Column(name = "provider_category", length = 32) private String providerCategory;
    @Column(name = "footer_text", length = 200) private String footerText;
    @Column(name = "header_text", length = 200) private String headerText;
    @Column(name = "header_example", length = 500) private String headerExample;
    @Column(name = "body_examples_json", columnDefinition = "TEXT") private String bodyExamplesJson;
    @Column(name = "buttons_json", columnDefinition = "TEXT") private String buttonsJson;
    @Column(name = "provider_status", length = 32) private String providerStatus;
    @Column(name = "provider_status_reason", length = 500) private String providerStatusReason;
    @Column(name = "approved_by", length = 100) private String approvedBy;
    @Column(name = "approved_at") private LocalDateTime approvedAt;
    @CreationTimestamp @Column(name = "created_at", nullable = false, updatable = false) private LocalDateTime createdAt;
    @UpdateTimestamp @Column(name = "updated_at", nullable = false) private LocalDateTime updatedAt;
    @Column(name = "created_by", nullable = false, length = 100)
    @Builder.Default private String createdBy = "SYSTEM";
    @Column(name = "updated_by", nullable = false, length = 100)
    @Builder.Default private String updatedBy = "SYSTEM";
}
