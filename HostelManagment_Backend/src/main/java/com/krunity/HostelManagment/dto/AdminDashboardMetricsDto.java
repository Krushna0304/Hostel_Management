package com.krunity.HostelManagment.dto;

import lombok.*;

/**
 * Admin Dashboard Metrics DTO
 * Contains system-wide KPI metrics
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminDashboardMetricsDto {
    private Long totalUsers;
    private Long totalOwners;
    private Long totalTenants;
    private Long totalHostels;
    private Long activeAgreements;
    private Long pendingPayments;
}
