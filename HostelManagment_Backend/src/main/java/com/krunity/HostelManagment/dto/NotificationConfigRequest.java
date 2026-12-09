package com.krunity.HostelManagment.dto;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * DTO for notification configuration requests
 */

public class NotificationConfigRequest {
    private Boolean enabled;
    private List<Integer> defaultLeadTimes;
    private Integer maxRetryAttempts;
    private Integer retryDelayMinutes;
    private Integer cleanupDaysThreshold;

    public Map<String, Object> toConfigMap() {
        Map<String, Object> config = new HashMap<>();
        if (enabled != null) config.put("enabled", enabled);
        if (defaultLeadTimes != null) config.put("defaultLeadTimes", defaultLeadTimes);
        if (maxRetryAttempts != null) config.put("maxRetryAttempts", maxRetryAttempts);
        if (retryDelayMinutes != null) config.put("retryDelayMinutes", retryDelayMinutes);
        if (cleanupDaysThreshold != null) config.put("cleanupDaysThreshold", cleanupDaysThreshold);
        return config;
    }

    // Getters and setters
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }

    public List<Integer> getDefaultLeadTimes() { return defaultLeadTimes; }
    public void setDefaultLeadTimes(List<Integer> defaultLeadTimes) { this.defaultLeadTimes = defaultLeadTimes; }

    public Integer getMaxRetryAttempts() { return maxRetryAttempts; }
    public void setMaxRetryAttempts(Integer maxRetryAttempts) { this.maxRetryAttempts = maxRetryAttempts; }

    public Integer getRetryDelayMinutes() { return retryDelayMinutes; }
    public void setRetryDelayMinutes(Integer retryDelayMinutes) { this.retryDelayMinutes = retryDelayMinutes; }

    public Integer getCleanupDaysThreshold() { return cleanupDaysThreshold; }
    public void setCleanupDaysThreshold(Integer cleanupDaysThreshold) { this.cleanupDaysThreshold = cleanupDaysThreshold; }
}