package com.krunity.HostelManagment.dto;

import com.krunity.HostelManagment.enums.SupportMessageAuthorType;
import com.krunity.HostelManagment.enums.SupportMessageVisibility;
import com.krunity.HostelManagment.enums.SupportRequesterType;
import com.krunity.HostelManagment.enums.SupportTicketCategory;
import com.krunity.HostelManagment.enums.SupportTicketPriority;
import com.krunity.HostelManagment.enums.SupportTicketStatus;
import com.krunity.HostelManagment.enums.SupportTicketType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
public class SupportTicketDto {

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class CreateTicketRequest {
        @NotBlank @Size(max = 255) private String subject;
        @NotBlank @Size(max = 10000) private String description;
        @NotNull private SupportTicketCategory category;
        @Size(max = 60) private String relatedResourceType;
        @Size(max = 100) private String relatedResourceId;
        @Size(max = 1000) private String contextSummary;
    }

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class CreateExternalRequest {
        @NotBlank @Size(max = 100) private String name;
        @NotBlank @Email @Size(max = 254) private String email;
        @Size(max = 20) private String phone;
        @NotBlank @Size(max = 255) private String subject;
        @NotBlank @Size(max = 10000) private String message;
        @NotNull private SupportTicketCategory category;
        /** Honeypot. Real clients leave it empty. */
        @Size(max = 0) private String website;
    }

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class ReplyRequest {
        @NotBlank @Size(max = 10000) private String message;
        private boolean internalNote;
    }

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class AssignmentRequest {
        private UUID assignedAdminId;
    }

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class UpdateTicketRequest {
        private SupportTicketStatus status;
        private SupportTicketPriority priority;
        private SupportTicketType ticketType;
        @Size(max = 1000) private String reason;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TicketSummary {
        private UUID ticketId;
        private String ticketNumber;
        private String requesterName;
        private String requesterEmail;
        private SupportRequesterType requesterType;
        private String requesterRole;
        private String subject;
        private SupportTicketType ticketType;
        private SupportTicketCategory category;
        private SupportTicketPriority priority;
        private SupportTicketStatus status;
        private UUID assignedAdminId;
        private String assignedAdminName;
        private String relatedResourceType;
        private String relatedResourceId;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
        private LocalDateTime firstResponseDueAt;
        private LocalDateTime resolutionDueAt;
        private boolean firstResponseBreached;
        private boolean resolutionBreached;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TicketMessage {
        private UUID messageId;
        private String authorName;
        private SupportMessageAuthorType authorType;
        private SupportMessageVisibility visibility;
        private String body;
        private LocalDateTime createdAt;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TicketActivity {
        private UUID activityId;
        private String actorName;
        private String action;
        private String details;
        private LocalDateTime createdAt;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TicketDetail {
        private TicketSummary ticket;
        private String description;
        private String contextSummary;
        private List<TicketMessage> messages;
        private List<TicketActivity> activity;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TicketPage {
        private List<TicketSummary> tickets;
        private long totalElements;
        private int totalPages;
        private int currentPage;
        private int pageSize;
        private boolean hasPreviousPage;
        private boolean hasNextPage;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TicketMetrics {
        private long openTickets;
        private long unassignedTickets;
        private long criticalTickets;
        private long firstResponseBreaches;
        private long resolutionBreaches;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class AgentOption {
        private UUID userId;
        private String displayName;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ExternalVerificationResponse {
        private UUID ticketId;
        private String ticketNumber;
        private String accessToken;
        private String message;
    }
}
