package com.krunity.HostelManagment.Mapper;

import com.krunity.HostelManagment.dto.SecurityEventDto;
import com.krunity.HostelManagment.model.SecurityAuditEvent;

import org.springframework.stereotype.Component;

@Component
public class SecurityEventMapper {

    public static SecurityEventDto toDto(SecurityAuditEvent event) {

        return new SecurityEventDto(
                event.getEventId(),
                event.getUserId(),
                event.getUsername(),
                event.getEventType(),
                event.isSuccess(),
                event.getIpAddress(),
                event.getUserAgent(),
                event.getCreatedAt()
        );
    }
}