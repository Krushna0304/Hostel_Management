package com.krunity.HostelManagment.model;

import com.krunity.HostelManagment.enums.SupportTicketCategory;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/** Unverified public support intake. It becomes a visible ticket only after email verification. */
@Entity
@Table(name = "external_support_requests", indexes = @Index(name = "idx_external_support_email_created", columnList = "requester_email,created_at"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExternalSupportRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "external_request_id", nullable = false, updatable = false)
    private UUID externalRequestId;

    @Column(name = "verification_token", nullable = false, unique = true, length = 64)
    private String verificationToken;

    @Column(name = "requester_name", nullable = false, length = 100)
    private String requesterName;

    @Column(name = "email", nullable = false, length = 254)
    private String email;

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "subject", nullable = false, length = 255)
    private String subject;

    @Column(name = "message", nullable = false, columnDefinition = "TEXT")
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 40)
    private SupportTicketCategory category;

    @Column(name = "verification_expires_at", nullable = false)
    private LocalDateTime verificationExpiresAt;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "ticket_id")
    private UUID ticketId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
