package com.krunity.HostelManagment.dto;

@lombok.Data
@lombok.Builder
public class FeatureStatistics {
    private long totalFeatures;
    private long activeFeatures;
    private long inactiveFeatures;
}