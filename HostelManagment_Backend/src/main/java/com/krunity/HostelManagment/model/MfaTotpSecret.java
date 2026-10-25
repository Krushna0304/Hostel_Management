package com.krunity.HostelManagment.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "mfa_totp_secrets")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MfaTotpSecret {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Column(name = "encrypted_secret", nullable = false, columnDefinition = "TEXT")
    private String encryptedSecret;

    @Column(name = "backup_codes_generated_at")
    private LocalDateTime backupCodesGeneratedAt;

    @Builder.Default
    @Column(name = "enrollment_failed_attempts", nullable = false, columnDefinition = "INTEGER NOT NULL DEFAULT 0")
    private int enrollmentFailedAttempts = 0;

    @Column(name = "enrollment_locked_until")
    private LocalDateTime enrollmentLockedUntil;

    @Builder.Default
    @Column(name = "verification_failed_attempts", nullable = false, columnDefinition = "INTEGER NOT NULL DEFAULT 0")
    private int verificationFailedAttempts = 0;

    @Column(name = "verification_locked_until")
    private LocalDateTime verificationLockedUntil;

    @Builder.Default
    @Column(name = "recovery_failed_attempts", nullable = false, columnDefinition = "INTEGER NOT NULL DEFAULT 0")
    private int recoveryFailedAttempts = 0;

    @Column(name = "recovery_locked_until")
    private LocalDateTime recoveryLockedUntil;

    @Builder.Default
    @Column(name = "disable_failed_attempts", nullable = false, columnDefinition = "INTEGER NOT NULL DEFAULT 0")
    private int disableFailedAttempts = 0;

    @Column(name = "disable_locked_until")
    private LocalDateTime disableLockedUntil;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
