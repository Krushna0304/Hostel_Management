package com.krunity.HostelManagment.dto;

import com.krunity.HostelManagment.enums.FeatureValueType;
import lombok.*;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
@Builder
public class AdminSubscriptionPlanDto {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreatePlanRequest implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private String name;
        private Boolean isCustom;
        private String slug;
        private String description;
        private Boolean isDefaultPlan;
        private Map<String, Object> metadata;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreatePlanVersionRequest implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private BigDecimal priceMonthly;
        private BigDecimal priceQuarterly;
        private BigDecimal priceAnnual;
        private Integer trialDays;
        private Integer gracePeriodDays;
        private List<FeatureRequest> features;
        private Map<String, Object> metadata;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FeatureRequest implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private String featureCode;
        private String featureMasterId;
        private String featureName;
        private String description;
        private FeatureValueType valueType;
        private Boolean isIncluded;
        private Long limitValue;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdatePlanRequest implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private String name;
        private String description;
        private Boolean isCustom;
        private Boolean isDefaultPlan;
        private Map<String, Object> metadata;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdatePlanVersionRequest implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private BigDecimal priceMonthly;
        private BigDecimal priceQuarterly;
        private BigDecimal priceAnnual;
        private Integer trialDays;
        private Integer gracePeriodDays;
        private List<FeatureRequest> features;
        private Map<String, Object> metadata;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlanSummary implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private UUID id;
        private String name;
        private String slug;
        private String description;
        private Boolean isActive;
        private Boolean isCustom;
        private Boolean isDefaultPlan;
        private UUID currentVersionId;
        private Integer currentVersionNumber;
        private BigDecimal priceMonthly;
        private BigDecimal priceQuarterly;
        private BigDecimal priceAnnual;
        private List<String> availableBillingCycles;
        private Integer trialDays;
        private Integer gracePeriodDays;
        private Integer totalFeatures;
        private Integer includedFeatures;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlanDetail implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private UUID id;
        private String name;
        private String slug;
        private String description;
        private Boolean isActive;
        private Boolean isCustom;
        private Boolean isDefaultPlan;
        private Map<String, Object> metadata;
        private UUID currentVersionId;
        private Integer currentVersionNumber;
        private BigDecimal priceMonthly;
        private BigDecimal priceQuarterly;
        private BigDecimal priceAnnual;
        private List<String> availableBillingCycles;
        private Integer trialDays;
        private Integer gracePeriodDays;
        private Boolean versionLocked;
        private List<FeatureInfo> features;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
        private String createdByName;
        private String updatedByName;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FeatureInfo implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private UUID id;
        private UUID featureMasterId;
        private String featureCode;
        private String featureName;
        private String description;
        private FeatureValueType valueType;
        private Boolean isIncluded;
        private Long limitValue;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlanVersionSummary implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private UUID versionId;
        private UUID planId;
        private String planName;
        private Integer versionNumber;
        private BigDecimal priceMonthly;
        private BigDecimal priceQuarterly;
        private BigDecimal priceAnnual;
        private List<String> availableBillingCycles;
        private Integer trialDays;
        private Integer gracePeriodDays;
        private Boolean isCurrent;
        private Boolean isLocked;
        private Integer totalFeatures;
        private Integer includedFeatures;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlanVersionDetail implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private UUID versionId;
        private UUID planId;
        private String planName;
        private Integer versionNumber;
        private BigDecimal priceMonthly;
        private BigDecimal priceQuarterly;
        private BigDecimal priceAnnual;
        private List<String> availableBillingCycles;
        private Integer trialDays;
        private Integer gracePeriodDays;
        private Boolean isCurrent;
        private Boolean isLocked;
        private List<FeatureInfo> features;
        private Map<String, Object> metadata;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SetCurrentVersionRequest implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private UUID versionId;
        private String reason;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlanFilter implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private String search;
        private Boolean isActive;
        private Boolean isCustom;
        private Integer pageNumber;
        private Integer pageSize;
        private String sortBy;
        private String sortDirection;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActivationRequest implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private Boolean isActive;
        private String reason;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlanListResponse implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private List<PlanSummary> plans;
        private Integer totalElements;
        private Integer totalPages;
        private Integer currentPage;
        private Integer pageSize;
        private Boolean hasNextPage;
        private Boolean hasPreviousPage;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlanVersionListResponse implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private List<PlanVersionSummary> versions;
        private Integer totalElements;
        private Integer totalPages;
        private Integer currentPage;
        private Integer pageSize;
        private Boolean hasNextPage;
        private Boolean hasPreviousPage;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActionResponse implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private Boolean success;
        private String message;
        private UUID planId;
        private UUID versionId;
        private LocalDateTime timestamp;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlanStatisticsResponse implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private Integer totalPlans;
        private Integer activePlans;
        private Integer inactivePlans;
        private Integer customPlans;
        private Integer defaultPlans;
        private Integer totalVersions;
        private Integer activeVersions;
        private Integer inUseVersions;
        private Integer totalSubscriptions;
        private BigDecimal avgPriceMonthly;
        private LocalDateTime timestamp;
    }
}
