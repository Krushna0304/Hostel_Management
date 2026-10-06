package com.krunity.HostelManagment.model;

import jakarta.persistence.*;
import lombok.*;
import com.krunity.HostelManagment.enums.FeatureValueType;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
    name = "owner_subscription_features",
    uniqueConstraints = {
        @UniqueConstraint(
            columnNames = {
                "owner_subscription_id",
                "feature_code"
            },
            name = "uk_owner_subscription_feature"
        )
    },
    indexes = {
        @Index(
            name = "idx_owner_subscription_features_subscription",
            columnList = "owner_subscription_id"
        ),
        @Index(
            name = "idx_owner_subscription_features_code",
            columnList = "feature_code"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OwnerSubscriptionFeature {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(
        name = "owner_subscription_feature_id",
        updatable = false,
        nullable = false
    )
    private UUID ownerSubscriptionFeatureId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "owner_subscription_id",
        nullable = false
    )
    private OwnerSubscription ownerSubscription;

    @Column(name = "feature_code", length = 100, nullable = false)
    private String featureCode;

    @Column(name = "feature_name", length = 100, nullable = false)
    private String featureName;

    @Enumerated(EnumType.STRING)
    @Column(name = "value_type", length = 20, nullable = false)
    private FeatureValueType valueType;

    @Column(name = "is_included", nullable = false)
    @Builder.Default
    private Boolean isIncluded = false;

    @Column(name = "limit_value")
    private Long limitValue;

    /*
     * Optional:
     * Useful when Admin explicitly overrides a feature
     * for a particular owner.
     */
    @Column(name = "is_customized", nullable = false)
    @Builder.Default
    private Boolean isCustomized = false;

    @CreationTimestamp
    @Column(
        name = "created_at",
        updatable = false,
        nullable = false
    )
    private LocalDateTime createdAt;
}