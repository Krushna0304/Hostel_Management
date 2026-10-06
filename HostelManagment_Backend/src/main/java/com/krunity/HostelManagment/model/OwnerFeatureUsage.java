package com.krunity.HostelManagment.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
    name = "owner_feature_usage",
    uniqueConstraints = {
        @UniqueConstraint(
            columnNames = {
                "owner_id",
                "feature_code"
            },
            name = "uk_owner_feature_usage"
        )
    },
    indexes = {
        @Index(
            name = "idx_owner_feature_usage_owner",
            columnList = "owner_id"
        ),
        @Index(
            name = "idx_owner_feature_usage_feature",
            columnList = "feature_code"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OwnerFeatureUsage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(
        name = "usage_id",
        updatable = false,
        nullable = false
    )
    private UUID usageId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(name = "feature_code", length = 100, nullable = false)
    private String featureCode;

    @Column(name = "used_value", nullable = false)
    @Builder.Default
    private Long usedValue = 0L;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}