package com.krunity.HostelManagment.model;

import com.krunity.HostelManagment.enums.SupportRequesterType;
import com.krunity.HostelManagment.enums.SupportTicketCategory;
import com.krunity.HostelManagment.enums.SupportTicketPriority;
import com.krunity.HostelManagment.enums.SupportTicketStatus;
import com.krunity.HostelManagment.enums.SupportTicketType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(name = "support_tickets", indexes = {
        @Index(name = "idx_support_status_updated", columnList = "status,updated_at"),
        @Index(name = "idx_support_assignee_status", columnList = "assigned_admin_id,status"),
        @Index(name = "idx_support_requester_updated", columnList = "requester_id,updated_at"),
        @Index(name = "idx_support_first_response_due", columnList = "first_response_due_at")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportTicket {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "ticket_id", nullable = false, updatable = false)
    private UUID ticketId;

    @Column(name = "ticket_number", nullable = false, unique = true, updatable = false, length = 24)
    private String ticketNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requester_id")
    private User requester;

    @Enumerated(EnumType.STRING)
    @Column(name = "requester_type", nullable = false, length = 30)
    private SupportRequesterType requesterType;

    @Column(name = "external_requester_name", length = 100)
    private String externalRequesterName;

    @Column(name = "external_requester_email", length = 254)
    private String externalRequesterEmail;

    @Column(name = "external_requester_phone", length = 20)
    private String externalRequesterPhone;

    /** A bearer token is only issued after the external requester verifies their email. */
    @Column(name = "external_access_token", unique = true, length = 64)
    private String externalAccessToken;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_admin_id")
    private User assignedAdmin;

    @Enumerated(EnumType.STRING)
    @Column(name = "ticket_type", nullable = false, length = 30)
    private SupportTicketType ticketType;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 40)
    private SupportTicketCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 20)
    private SupportTicketPriority priority;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private SupportTicketStatus status;

    @Column(name = "subject", nullable = false, length = 255)
    private String subject;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "related_resource_type", length = 60)
    private String relatedResourceType;

    @Column(name = "related_resource_id", length = 100)
    private String relatedResourceId;

    @Column(name = "context_summary", columnDefinition = "TEXT")
    private String contextSummary;

    @Column(name = "first_response_due_at")
    private LocalDateTime firstResponseDueAt;

    @Column(name = "resolution_due_at")
    private LocalDateTime resolutionDueAt;

    @Column(name = "first_responded_at")
    private LocalDateTime firstRespondedAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "last_requester_message_at")
    private LocalDateTime lastRequesterMessageAt;

    @Column(name = "last_agent_message_at")
    private LocalDateTime lastAgentMessageAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void initializeDefaults() {
        if (ticketNumber == null) {
            ticketNumber = "SUP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        }
        if (ticketType == null) ticketType = SupportTicketType.CUSTOMER_REQUEST;
        if (priority == null) priority = SupportTicketPriority.NORMAL;
        if (status == null) status = SupportTicketStatus.NEW;
        if (requesterType == null) requesterType = SupportRequesterType.REGISTERED_USER;
    }
}
