package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.model.EventMaster;
import com.krunity.HostelManagment.repository.EventMasterRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class EventMasterService {
    private static final Pattern VALID_EVENT_NAME = Pattern.compile("[A-Z][A-Z0-9_]{0,99}");

    private final EventMasterRepository eventMasterRepository;

    public EventMasterService(EventMasterRepository eventMasterRepository) {
        this.eventMasterRepository = eventMasterRepository;
    }

    @Transactional(readOnly = true)
    public List<EventMaster> events() {
        return eventMasterRepository.findAllByOrderByEventNameAsc();
    }

    @Transactional
    public EventMaster createEvent(String eventName, String actor) {
        String normalizedEventName = normalizeEventName(eventName);
        if (eventMasterRepository.existsByEventName(normalizedEventName)) {
            throw new IllegalStateException("An event named " + normalizedEventName + " already exists");
        }
        String normalizedActor = normalizeActor(actor);
        return eventMasterRepository.save(EventMaster.builder()
                .eventName(normalizedEventName)
                .createdBy(normalizedActor)
                .updatedBy(normalizedActor)
                .active(true)
                .build());
    }

    @Transactional(readOnly = true)
    public String requireActiveEvent(String eventName) {
        String normalizedEventName = normalizeEventName(eventName);
        return eventMasterRepository.findByEventNameAndActiveTrue(normalizedEventName)
                .map(EventMaster::getEventName)
                .orElseThrow(() -> new IllegalArgumentException("Select an active notification event"));
    }

    private String normalizeEventName(String eventName) {
        if (eventName == null || eventName.isBlank()) {
            throw new IllegalArgumentException("Event name is required");
        }
        String normalized = eventName.trim().toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        if (!VALID_EVENT_NAME.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Event name must start with a letter and contain only letters, numbers, or underscores");
        }
        return normalized;
    }

    private String normalizeActor(String actor) {
        if (actor == null || actor.isBlank()) {
            throw new IllegalArgumentException("An authenticated admin is required to create an event");
        }
        return actor.trim();
    }
}
