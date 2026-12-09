package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.model.EventMaster;
import com.krunity.HostelManagment.repository.EventMasterRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EventMasterServiceTest {
    private final EventMasterRepository repository = mock(EventMasterRepository.class);
    private final EventMasterService service = new EventMasterService(repository);

    @Test
    void createsNormalizedActiveEventWithAdminAuditFields() {
        when(repository.existsByEventName("RENT_REMINDER")).thenReturn(false);
        when(repository.save(any(EventMaster.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EventMaster event = service.createEvent("Rent Reminder", "admin@example.com");

        assertEquals("RENT_REMINDER", event.getEventName());
        assertEquals("admin@example.com", event.getCreatedBy());
        assertEquals("admin@example.com", event.getUpdatedBy());
        org.junit.jupiter.api.Assertions.assertTrue(event.isActive());
    }

    @Test
    void rejectsDuplicateEvents() {
        when(repository.existsByEventName("RENT_REMINDER")).thenReturn(true);

        assertThrows(IllegalStateException.class,
                () -> service.createEvent("Rent Reminder", "admin@example.com"));
    }

    @Test
    void requiresAnExistingActiveEventForPoliciesAndTemplates() {
        when(repository.findByEventNameAndActiveTrue("RENT_REMINDER")).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.requireActiveEvent("Rent Reminder"));
        verify(repository).findByEventNameAndActiveTrue("RENT_REMINDER");
    }
}
