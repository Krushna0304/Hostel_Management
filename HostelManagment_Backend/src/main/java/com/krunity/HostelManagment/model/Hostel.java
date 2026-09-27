package com.krunity.HostelManagment.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "hostels",
        uniqueConstraints = {
            @UniqueConstraint(columnNames = {"hostel_name", "owner_id"})
        })
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class Hostel {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "hostel_id", updatable = false, nullable = false)
    private UUID hostelId;

    @Column(name = "hostel_name", length = 100, nullable = false)
    private String hostelName;

    @Column(name = "hostel_address", columnDefinition = "TEXT", nullable = false)
    private String hostelAddress;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(name = "created_at", nullable = false)
    @CreationTimestamp
    private LocalDateTime createdAt;

    // Admin-level status management (added for Admin Hostel Management)
    @Column(name = "admin_status", nullable = false, length = 50)
    @Builder.Default
    private String adminStatus = "ACTIVE";  // ACTIVE, SUSPENDED, PENDING_APPROVAL

    @Column(name = "admin_suspended_at")
    private LocalDateTime adminSuspendedAt;

    @Column(name = "admin_suspension_reason", columnDefinition = "TEXT")
    private String adminSuspensionReason;

    @Column(name = "admin_suspended_by")
    private UUID adminSuspendedBy;

    @Column(name = "admin_approved_at")
    private LocalDateTime adminApprovedAt;

    @Column(name = "admin_approved_by")
    private UUID adminApprovedBy;
}
