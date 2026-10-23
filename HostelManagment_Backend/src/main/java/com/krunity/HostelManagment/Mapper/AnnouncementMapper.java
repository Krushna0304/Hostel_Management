package com.krunity.HostelManagment.Mapper;

import com.krunity.HostelManagment.dto.AnnouncementResponse;
import com.krunity.HostelManagment.model.Announcement;

public class AnnouncementMapper {
    
    public static AnnouncementResponse toResponse(Announcement announcement) {
        return AnnouncementResponse.builder()
                .announcementId(announcement.getAnnouncementId())
                .hostelId(announcement.getHostel() != null ? announcement.getHostel().getHostelId() : null)
                .hostelName(announcement.getHostel() != null ? announcement.getHostel().getHostelName() : null)
                .title(announcement.getTitle())
                .message(announcement.getMessage())
                .createdBy(announcement.getCreatedBy())
                .createdAt(announcement.getCreatedAt())
                .build();
    }
}
