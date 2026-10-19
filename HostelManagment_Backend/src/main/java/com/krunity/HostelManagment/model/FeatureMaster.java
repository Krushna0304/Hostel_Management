package com.krunity.HostelManagment.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import com.krunity.HostelManagment.enums.FeatureValueType;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;

/**
 * Feature Master Entity
 * Central repository for all available subscription features
 * Referenced by SubscriptionVersionFeature for versioning and customization
 */
@Entity
@Table(
    name = "feature_master",
    uniqueConstraints = {
        @UniqueConstraint(
            columnNames = "feature_code",
            name = "uk_feature_master_code"
        )
    },
    indexes = {
        @Index(
            name = "idx_feature_master_code",
            columnList = "feature_code"
        ),
        @Index(
            name = "idx_feature_master_active",
            columnList = "is_active"
        ),
        @Index(
            name = "idx_feature_master_created",
            columnList = "created_at"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(
        name = "feature_master_id",
        updatable = false,
        nullable = false
    )
    private UUID featureMasterId;

    @Column(
        name = "feature_code",
        length = 100,
        nullable = false,
        unique = true
    )
    private String featureCode;

    @Column(
        name = "feature_name",
        length = 100,
        nullable = false
    )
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

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;
    
    @CreationTimestamp
    @Column(
        name = "created_at",
        updatable = false,
        nullable = false
    )
    private LocalDateTime createdAt;
    
    @UpdateTimestamp
    @Column(
        name = "updated_at",
        nullable = false
    )
    private LocalDateTime updatedAt;
    
    /**
     * One-to-many relationship with SubscriptionVersionFeature
     * A feature master can be referenced by multiple version features
    */
   @OneToMany(
       mappedBy = "featureMaster",
       cascade = CascadeType.DETACH,
       fetch = FetchType.LAZY
    )
    @Builder.Default
    private Set<SubscriptionVersionFeature> versionFeatures = new HashSet<>();

    /**
     * Add a version feature reference
     */
    public void addVersionFeature(SubscriptionVersionFeature versionFeature) {
        versionFeatures.add(versionFeature);
        versionFeature.setFeatureMaster(this);
    }

    /**
     * Remove a version feature reference
     */
    public void removeVersionFeature(SubscriptionVersionFeature versionFeature) {
        versionFeatures.remove(versionFeature);
        versionFeature.setFeatureMaster(null);
    }
}
