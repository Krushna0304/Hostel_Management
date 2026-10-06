package com.krunity.HostelManagment.exception;

/**
 * Thrown when an owner tries to exceed their subscription quota limits
 * Includes details about feature, current usage, and limit
 */
public class QuotaExceededException extends RuntimeException {
    private final String featureCode;
    private final long currentUsage;
    private final long limit;
    private final long requestedAmount;

    public QuotaExceededException(String featureCode, long currentUsage, long limit, long requestedAmount) {
        super(String.format(
            "Quota exceeded for feature '%s': current=%d, limit=%d, requested=%d",
            featureCode, currentUsage, limit, requestedAmount
        ));
        this.featureCode = featureCode;
        this.currentUsage = currentUsage;
        this.limit = limit;
        this.requestedAmount = requestedAmount;
    }

    public String getFeatureCode() {
        return featureCode;
    }

    public long getCurrentUsage() {
        return currentUsage;
    }

    public long getLimit() {
        return limit;
    }

    public long getRequestedAmount() {
        return requestedAmount;
    }
}
