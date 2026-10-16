package com.krunity.HostelManagment.dto;

import com.krunity.HostelManagment.enums.PaymentReviewStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public final class AdminPaymentDto {
    private AdminPaymentDto() { }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PaymentFilter {
        private String search;
        private String scope;
        private String paymentType;
        private String paymentStatus;
        private String reviewStatus;
        private UUID ownerId;
        private LocalDate fromDate;
        private LocalDate toDate;
        @Builder.Default private Integer pageNumber = 0;
        @Builder.Default private Integer pageSize = 20;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PaymentRecord {
        private UUID sourceId;
        private String sourceType;
        private String scope;
        private String paymentType;
        private String paymentStatus;
        private BigDecimal amount;
        private String currency;
        private String mode;
        private String provider;
        private String providerOrderId;
        private String paymentReference;
        private UUID ownerId;
        private String ownerName;
        private UUID payerId;
        private String payerName;
        private String description;
        private LocalDateTime occurredAt;
        private PaymentReviewStatus reviewStatus;
        private String reviewNote;
        private String reviewedBy;
        private LocalDateTime reviewedAt;
        private boolean actionRequired;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PaymentPage {
        private List<PaymentRecord> payments;
        private long totalElements;
        private int totalPages;
        private int page;
        private int size;
        private boolean hasNextPage;
        private boolean hasPreviousPage;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PaymentSummary {
        private BigDecimal completedVolume;
        private BigDecimal pendingVolume;
        private BigDecimal failedVolume;
        private BigDecimal platformBillingVolume;
        private BigDecimal ownerCollectionVolume;
        private long actionRequiredCount;
        private long openReviewCount;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class OwnerGatewayHealth {
        private UUID ownerId;
        private String ownerName;
        private String ownerUsername;
        private String maskedKeyId;
        private String verificationStatus;
        private Boolean active;
        private Boolean overrideDisabled;
        private String overrideReason;
        private LocalDateTime lastVerifiedAt;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class OwnerOption {
        private UUID ownerId;
        private String ownerName;
    }

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class ReviewRequest {
        private PaymentReviewStatus reviewStatus;
        private String note;
    }
}
