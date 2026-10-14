package com.krunity.HostelManagment.dto;

import com.krunity.HostelManagment.enums.FeatureValueType;
import lombok.*;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Feature Master DTOs
 * Data transfer objects for feature master API endpoints
 */
public class FeatureMasterDto {

    /**
     * Request DTO for creating a new feature
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CreateFeatureRequest implements Serializable {
        private static final long serialVersionUID = 1L;

        private String featureCode;
        private String featureName;
        private String featureDescription;
        private FeatureValueType valueType;
    }

    /**
     * Request DTO for updating a feature
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UpdateFeatureRequest implements Serializable {
        private static final long serialVersionUID = 1L;

        private String featureName;
        private String featureDescription;
        private FeatureValueType valueType;
    }

    /**
     * Request DTO for toggling feature status
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ToggleStatusRequest implements Serializable {
        private static final long serialVersionUID = 1L;

        private String reason;
    }

    /**
     * Response DTO for feature detail
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class FeatureResponse implements Serializable {
        private static final long serialVersionUID = 1L;

        private UUID featureMasterId;
        private String featureCode;
        private String featureName;
        private String featureDescription;
        private FeatureValueType valueType;
        private Boolean isActive;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    /**
     * Response DTO for feature list item
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class FeatureListItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private UUID featureMasterId;
        private String featureCode;
        private String featureName;
        private String featureDescription;
        private FeatureValueType valueType;
        private Boolean isActive;
        private LocalDateTime createdAt;
    }

    /**
     * Response DTO for feature creation
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class FeatureCreateResponse implements Serializable {
        private static final long serialVersionUID = 1L;

        private UUID featureMasterId;
        private String featureCode;
        private String featureName;
        private Boolean isActive;
        private LocalDateTime createdAt;
        private String message;
    }

    /**
     * Response DTO for feature update
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class FeatureUpdateResponse implements Serializable {
        private static final long serialVersionUID = 1L;

        private UUID featureMasterId;
        private String featureCode;
        private String featureName;
        private LocalDateTime updatedAt;
        private String message;
    }

    /**
     * Response DTO for feature status change
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class FeatureStatusResponse implements Serializable {
        private static final long serialVersionUID = 1L;

        private UUID featureMasterId;
        private String featureCode;
        private Boolean isActive;
        private LocalDateTime updatedAt;
        private String message;
    }

    /**
     * Response DTO for feature deletion
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class FeatureDeleteResponse implements Serializable {
        private static final long serialVersionUID = 1L;

        private UUID featureMasterId;
        private String featureCode;
        private LocalDateTime deletedAt;
        private String message;
    }

    /**
     * Response DTO for feature statistics
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class FeatureStatisticsResponse implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long totalFeatures;
        private Long activeFeatures;
        private Long inactiveFeatures;
    }

    /**
     * Response DTO for batch operations
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class BatchFeatureResponse implements Serializable {
        private static final long serialVersionUID = 1L;

        private Integer totalCount;
        private Integer successCount;
        private Integer failureCount;
        private String message;
    }

    /**
     * Response DTO for feature search results
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class FeatureSearchResponse implements Serializable {
        private static final long serialVersionUID = 1L;

        private java.util.List<FeatureListItem> features;
        private Integer totalElements;
        private Integer totalPages;
        private Integer currentPage;
        private Integer pageSize;
        private Boolean hasNextPage;
        private Boolean hasPreviousPage;
    }
}
