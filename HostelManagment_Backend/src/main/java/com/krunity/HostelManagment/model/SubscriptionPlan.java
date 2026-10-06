package com.krunity.HostelManagment.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
    name = "subscription_plans",
    uniqueConstraints = {
        @UniqueConstraint(
            columnNames = "plan_slug",
            name = "uk_subscription_plans_slug"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "plan_id", updatable = false, nullable = false)
    private UUID planId;

    @Column(name = "plan_name", length = 100, nullable = false)
    private String planName;

    @Column(name = "plan_slug", length = 50, nullable = false)
    private String planSlug;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "is_default_plan", nullable = false)
    @Builder.Default
    private Boolean isDefaultPlan = false;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}