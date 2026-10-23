package com.krunity.HostelManagment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnnouncementResponse {
    
    private UUID announcementId;
    
    private UUID hostelId;
    
    private String hostelName;
    
    private String title;
    
    private String message;
    
    private String createdBy;
    
    private LocalDateTime createdAt;
}
