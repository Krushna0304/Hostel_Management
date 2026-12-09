package com.krunity.HostelManagment.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * DTO for scheduling notification requests
 */
public class ScheduleNotificationRequest {
    @NotNull
    private String agreementId;

    private List<Integer> leadTimes; // Days before expiry

    // Getters and setters
    public String getAgreementId() { return agreementId; }
    public void setAgreementId(String agreementId) { this.agreementId = agreementId; }

    public List<Integer> getLeadTimes() { return leadTimes; }
    public void setLeadTimes(List<Integer> leadTimes) { this.leadTimes = leadTimes; }
}
