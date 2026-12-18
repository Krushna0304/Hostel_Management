package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.OwnerDashboardDto;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.HostelRepository;
import com.krunity.HostelManagment.repository.PaymentRequestScheduleRepository;
import com.krunity.HostelManagment.repository.RoomAllotmentRepository;
import com.krunity.HostelManagment.repository.RoomRepository;
import com.krunity.HostelManagment.repository.TransactionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OwnerDashboardServiceTest {

    @Test
    void usesZeroSafeComparisonAndReturnsEmptyCollections() {
        HostelRepository hostels = mock(HostelRepository.class);
        PaymentRequestScheduleRepository schedules = mock(PaymentRequestScheduleRepository.class);
        RoomRepository rooms = mock(RoomRepository.class);
        RoomAllotmentRepository allotments = mock(RoomAllotmentRepository.class);
        TransactionRepository transactions = mock(TransactionRepository.class);
        AllotmentService allotmentService = mock(AllotmentService.class);
        PaymentScheduleService paymentScheduleService = mock(PaymentScheduleService.class);
        OwnerDashboardService service = new OwnerDashboardService(hostels, schedules, rooms, allotments, transactions,allotmentService,paymentScheduleService);
        UUID ownerId = UUID.randomUUID();
        User owner = User.builder().userId(ownerId).displayName("Test Owner").build();

        when(hostels.findByOwner_UserId(ownerId)).thenReturn(List.of());
        when(schedules.sumCompletedPaymentsForOwnerDashboard(any(), any(), any(), any(), any())).thenReturn(500L, 0L);
        when(schedules.sumOutstandingDueForOwnerDashboard(any(), any(), any(), any())).thenReturn(0L);
        when(schedules.sumOverdueForOwnerDashboard(any(), any(), any(), any())).thenReturn(0L);
        when(schedules.countOverdueTenantsForOwnerDashboard(any(), any(), any(), any())).thenReturn(0L);
        when(schedules.sumExpectedCollectionsForOwnerDashboard(any(), any(), any(), any(), any())).thenReturn(0L);
        when(schedules.sumDueAndAppliedForOwnerDashboard(any(), any(), any(), any(), any()))
                .thenReturn(java.util.Collections.singletonList(new Object[] { 0L, 0L }));
        when(schedules.sumCompletedPaymentsByDayForOwnerDashboard(any(), any(), any(), any(), any())).thenReturn(List.of());
        when(schedules.findRecentCompletedForOwnerDashboard(any(), any(), any(), any(), any(), any())).thenReturn(Page.empty());
        when(rooms.sumUsableBedsForOwnerDashboard(any(), any())).thenReturn(0L);
        when(allotments.countOccupyingBedsForOwnerDashboard(any(), any(), any(), any())).thenReturn(0L);
        when(allotments.countActiveTenantsForOwnerDashboard(any(), any(), any(), any())).thenReturn(0L);
        when(allotments.findExpiringForOwnerDashboard(any(), any(), any(), any(), any(), any())).thenReturn(Page.empty());
        when(transactions.sumCompletedInstallmentPaymentsByModeForOwnerDashboard(any(), any(), any(), any(), any())).thenReturn(List.of());

        OwnerDashboardDto dashboard = service.getSummary(null, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 24),owner);

        assertEquals(500L, dashboard.getSummary().getTotalCollected().getAmount());
        assertEquals(500L, dashboard.getSummary().getTotalCollected().getAbsoluteChange());
        assertNull(dashboard.getSummary().getTotalCollected().getPercentageChange());
        assertEquals(0L, dashboard.getSummary().getOutstandingDues());
        assertEquals(0L, dashboard.getSummary().getOccupancy().getUsableBeds());
        assertEquals(24, dashboard.getCollectionTrend().size());
    }
}
