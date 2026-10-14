package com.krunity.HostelManagment.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import com.krunity.HostelManagment.enums.FeatureValueType;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
    name = "subscription_version_features",
    uniqueConstraints = {
        @UniqueConstraint(
            columnNames = {"version_id", "feature_code"},
            name = "uk_version_feature_code"
        )
    },
    indexes = {
        @Index(
            name = "idx_version_features_version",
            columnList = "version_id"
        ),
        @Index(
            name = "idx_version_features_code",
            columnList = "feature_code"
        ),
        @Index(
            name = "idx_version_features_master",
            columnList = "feature_master_id"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionVersionFeature {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(
        name = "feature_id",
        updatable = false,
        nullable = false
    )
    private UUID featureId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "version_id", nullable = false)
    private SubscriptionPlanVersion version;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "feature_master_id", nullable = false)
    private FeatureMaster featureMaster;

    @Column(name = "feature_code", length = 100, nullable = false)
    private String featureCode;

    @Column(name = "feature_name", length = 100, nullable = false)
    private String featureName;

    @Column(
        name = "feature_description",
        columnDefinition = "TEXT"
    )
    private String featureDescription;

    @Enumerated(EnumType.STRING)
    @Column(name = "value_type", length = 20, nullable = false)
    @Builder.Default
    private FeatureValueType valueType = FeatureValueType.BOOLEAN;

    @Column(name = "is_included", nullable = false)
    @Builder.Default
    private Boolean isIncluded = false;

    /*
     * NULL = unlimited / not applicable
     *
     * Examples:
     * HOSTEL_LIMIT = 5
     * ROOM_LIMIT   = 500
     * ANALYTICS    = NULL
     */
    @Column(name = "limit_value")
    private Long limitValue;

    @CreationTimestamp
    @Column(
        name = "created_at",
        updatable = false,
        nullable = false
    )
    private LocalDateTime createdAt;
}