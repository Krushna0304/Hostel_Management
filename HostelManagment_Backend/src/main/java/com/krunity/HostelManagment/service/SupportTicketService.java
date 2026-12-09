package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.SupportTicketDto.AssignmentRequest;
import com.krunity.HostelManagment.dto.SupportTicketDto.AgentOption;
import com.krunity.HostelManagment.dto.SupportTicketDto.CreateExternalRequest;
import com.krunity.HostelManagment.dto.SupportTicketDto.CreateTicketRequest;
import com.krunity.HostelManagment.dto.SupportTicketDto.ExternalVerificationResponse;
import com.krunity.HostelManagment.dto.SupportTicketDto.ReplyRequest;
import com.krunity.HostelManagment.dto.SupportTicketDto.TicketActivity;
import com.krunity.HostelManagment.dto.SupportTicketDto.TicketDetail;
import com.krunity.HostelManagment.dto.SupportTicketDto.TicketMessage;
import com.krunity.HostelManagment.dto.SupportTicketDto.TicketMetrics;
import com.krunity.HostelManagment.dto.SupportTicketDto.TicketPage;
import com.krunity.HostelManagment.dto.SupportTicketDto.TicketSummary;
import com.krunity.HostelManagment.dto.SupportTicketDto.UpdateTicketRequest;
import com.krunity.HostelManagment.enums.SupportMessageAuthorType;
import com.krunity.HostelManagment.enums.SupportMessageVisibility;
import com.krunity.HostelManagment.enums.SupportRequesterType;
import com.krunity.HostelManagment.enums.SupportTicketCategory;
import com.krunity.HostelManagment.enums.SupportTicketPriority;
import com.krunity.HostelManagment.enums.SupportTicketStatus;
import com.krunity.HostelManagment.enums.SupportTicketType;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.exception.UnauthorizedException;
import com.krunity.HostelManagment.model.ExternalSupportRequest;
import com.krunity.HostelManagment.model.SupportTicket;
import com.krunity.HostelManagment.model.SupportTicketActivity;
import com.krunity.HostelManagment.model.SupportTicketMessage;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.ExternalSupportRequestRepository;
import com.krunity.HostelManagment.repository.SupportTicketActivityRepository;
import com.krunity.HostelManagment.repository.SupportTicketMessageRepository;
import com.krunity.HostelManagment.repository.SupportTicketRepository;
import com.krunity.HostelManagment.repository.UserRepository;
import com.krunity.HostelManagment.util.SecurityUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/** Secure customer-support workflow with separate public messages and internal notes. */
@Service
@Slf4j
public class SupportTicketService {

    private static final Collection<SupportTicketStatus> OPEN_STATUSES = EnumSet.of(
            SupportTicketStatus.NEW,
            SupportTicketStatus.IN_PROGRESS,
            SupportTicketStatus.WAITING_ON_CUSTOMER,
            SupportTicketStatus.WAITING_ON_INTERNAL);

    private final SupportTicketRepository ticketRepository;
    private final SupportTicketMessageRepository messageRepository;
    private final SupportTicketActivityRepository activityRepository;
    private final ExternalSupportRequestRepository externalRequestRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    @Value("${app.frontend.url:http://localhost:3000}")
    private String frontendUrl;

    @Value("${app.support.external.max-requests-per-hour:3}")
    private int maxExternalRequestsPerHour;

    @Value("${app.support.resolved-close-after-days:7}")
    private int resolvedCloseAfterDays;

    public SupportTicketService(
            SupportTicketRepository ticketRepository,
            SupportTicketMessageRepository messageRepository,
            SupportTicketActivityRepository activityRepository,
            ExternalSupportRequestRepository externalRequestRepository,
            UserRepository userRepository,
            NotificationService notificationService) {
        this.ticketRepository = ticketRepository;
        this.messageRepository = messageRepository;
        this.activityRepository = activityRepository;
        this.externalRequestRepository = externalRequestRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public TicketDetail createAuthenticatedTicket(CreateTicketRequest request) {
        User requester = currentUser();
        requireCustomerRole(requester);
        SupportTicket ticket = SupportTicket.builder()
                .requester(requester)
                .requesterType(SupportRequesterType.REGISTERED_USER)
                .ticketType(SupportTicketType.CUSTOMER_REQUEST)
                .category(request.getCategory())
                .priority(defaultPriority(request.getCategory()))
                .status(SupportTicketStatus.NEW)
                .subject(clean(request.getSubject()))
                .description(clean(request.getDescription()))
                .relatedResourceType(cleanNullable(request.getRelatedResourceType()))
                .relatedResourceId(cleanNullable(request.getRelatedResourceId()))
                .contextSummary(cleanNullable(request.getContextSummary()))
                .lastRequesterMessageAt(LocalDateTime.now())
                .build();
        applySla(ticket, LocalDateTime.now());
        ticket = ticketRepository.save(ticket);
        createMessage(ticket, requester, requester.getDisplayName(), SupportMessageAuthorType.REQUESTER,
                SupportMessageVisibility.PUBLIC, ticket.getDescription());
        recordActivity(ticket, requester, requester.getDisplayName(), "CREATED", "Ticket created by requester.");
        return adminDetail(ticket);
    }

    @Transactional(readOnly = true)
    public TicketPage getMyTickets(int page, int size) {
        User requester = currentUser();
        requireCustomerRole(requester);
        return toPage(ticketRepository.findByRequester_UserIdOrderByUpdatedAtDesc(
                requester.getUserId(), pageRequest(page, size)));
    }

    @Transactional(readOnly = true)
    public TicketDetail getMyTicket(UUID ticketId) {
        SupportTicket ticket = findTicket(ticketId);
        assertRequester(ticket, currentUser());
        return requesterDetail(ticket);
    }

    @Transactional
    public TicketDetail replyAsRequester(UUID ticketId, ReplyRequest request) {
        if (request.isInternalNote()) {
            throw new UnauthorizedException("Requesters cannot create internal notes.");
        }
        SupportTicket ticket = findTicket(ticketId);
        User requester = currentUser();
        assertRequester(ticket, requester);
        addRequesterReply(ticket, requester, requester.getDisplayName(), clean(request.getMessage()));
        return requesterDetail(ticket);
    }

    @Transactional
    public void submitExternalRequest(CreateExternalRequest request) {
        // A populated honeypot gets a success response but is never persisted or emailed.
        if (request.getWebsite() != null && !request.getWebsite().isBlank()) return;
        String email = clean(request.getEmail()).toLowerCase(Locale.ROOT);
        if (externalRequestRepository.countByEmailIgnoreCaseAndCreatedAtAfter(email, LocalDateTime.now().minusHours(1))
                >= Math.max(1, maxExternalRequestsPerHour)) {
            throw new IllegalArgumentException("Too many support requests from this email. Please try again later.");
        }
        ExternalSupportRequest externalRequest = ExternalSupportRequest.builder()
                .verificationToken(UUID.randomUUID().toString())
                .requesterName(clean(request.getName()))
                .email(email)
                .phone(cleanNullable(request.getPhone()))
                .subject(clean(request.getSubject()))
                .message(clean(request.getMessage()))
                .category(request.getCategory())
                .verificationExpiresAt(LocalDateTime.now().plusHours(24))
                .build();
        externalRequestRepository.save(externalRequest);
        String verificationUrl = frontendUrl + "/support/verify?token=" + externalRequest.getVerificationToken();
        sendEmailSafely(email, "Verify your HostelHub support request",
                "Use this secure link within 24 hours to submit your support request:\n\n" + verificationUrl
                        + "\n\nIf you did not request support, you can ignore this email.");
    }

    @Transactional
    public ExternalVerificationResponse verifyExternalRequest(String verificationToken) {
        ExternalSupportRequest request = externalRequestRepository.findByVerificationToken(clean(verificationToken))
                .orElseThrow(() -> new NotFoundException("This support verification link is invalid or has expired."));
        if (request.getVerifiedAt() != null || request.getTicketId() != null) {
            throw new IllegalArgumentException("This support verification link has already been used.");
        }
        if (request.getVerificationExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("This support verification link has expired. Please submit a new request.");
        }
        String accessToken = UUID.randomUUID().toString();
        SupportTicket ticket = SupportTicket.builder()
                .requesterType(SupportRequesterType.EXTERNAL_CONTACT)
                .externalRequesterName(request.getRequesterName())
                .externalRequesterEmail(request.getEmail())
                .externalRequesterPhone(request.getPhone())
                .externalAccessToken(accessToken)
                .ticketType(SupportTicketType.CUSTOMER_REQUEST)
                .category(request.getCategory())
                .priority(defaultPriority(request.getCategory()))
                .status(SupportTicketStatus.NEW)
                .subject(request.getSubject())
                .description(request.getMessage())
                .lastRequesterMessageAt(LocalDateTime.now())
                .build();
        applySla(ticket, LocalDateTime.now());
        ticket = ticketRepository.save(ticket);
        createMessage(ticket, null, request.getRequesterName(), SupportMessageAuthorType.REQUESTER,
                SupportMessageVisibility.PUBLIC, ticket.getDescription());
        recordActivity(ticket, null, request.getRequesterName(), "CREATED", "Verified external support request.");
        request.setVerifiedAt(LocalDateTime.now());
        request.setTicketId(ticket.getTicketId());
        externalRequestRepository.save(request);

        String portalUrl = frontendUrl + "/support/external?ticket=" + ticket.getTicketId() + "&token=" + accessToken;
        sendEmailSafely(request.getEmail(), "Support request " + ticket.getTicketNumber() + " created",
                "Your support request has been created. Use this private link to view or reply:\n\n" + portalUrl);
        return ExternalVerificationResponse.builder()
                .ticketId(ticket.getTicketId())
                .ticketNumber(ticket.getTicketNumber())
                .accessToken(accessToken)
                .message("Your support request is verified and has been submitted.")
                .build();
    }

    @Transactional(readOnly = true)
    public TicketDetail getExternalTicket(UUID ticketId, String accessToken) {
        return requesterDetail(requireExternalAccess(ticketId, accessToken));
    }

    @Transactional
    public TicketDetail replyAsExternalRequester(UUID ticketId, String accessToken, ReplyRequest request) {
        if (request.isInternalNote()) throw new UnauthorizedException("External requesters cannot create internal notes.");
        SupportTicket ticket = requireExternalAccess(ticketId, accessToken);
        addRequesterReply(ticket, null, ticket.getExternalRequesterName(), clean(request.getMessage()));
        return requesterDetail(ticket);
    }

    @Transactional(readOnly = true)
    public TicketPage getAdminTickets(String search, SupportTicketStatus status, SupportTicketPriority priority,
                                      SupportTicketCategory category, SupportRequesterType requesterType,
                                      UUID assignedAdminId, int page, int size) {
        return toPage(ticketRepository.findAdminTickets(
                search == null ? "" : search.trim(), status, priority, category, requesterType, assignedAdminId,
                pageRequest(page, size)));
    }

    @Transactional(readOnly = true)
    public TicketDetail getAdminTicket(UUID ticketId) {
        return adminDetail(findTicket(ticketId));
    }

    @Transactional
    public TicketDetail assignTicket(UUID ticketId, AssignmentRequest request) {
        User admin = currentAdmin();
        SupportTicket ticket = findTicket(ticketId);
        User assignee = request.getAssignedAdminId() == null ? null : findSupportAdmin(request.getAssignedAdminId());
        ticket.setAssignedAdmin(assignee);
        if (assignee != null && ticket.getStatus() == SupportTicketStatus.NEW) ticket.setStatus(SupportTicketStatus.IN_PROGRESS);
        ticketRepository.save(ticket);
        recordActivity(ticket, admin, admin.getDisplayName(), assignee == null ? "UNASSIGNED" : "ASSIGNED",
                assignee == null ? "Ticket unassigned." : "Assigned to " + assignee.getDisplayName() + ".");
        return adminDetail(ticket);
    }

    @Transactional
    public TicketDetail replyAsAdmin(UUID ticketId, ReplyRequest request) {
        User admin = currentAdmin();
        SupportTicket ticket = findTicket(ticketId);
        SupportMessageVisibility visibility = request.isInternalNote()
                ? SupportMessageVisibility.INTERNAL : SupportMessageVisibility.PUBLIC;
        createMessage(ticket, admin, admin.getDisplayName(), SupportMessageAuthorType.AGENT, visibility, clean(request.getMessage()));
        if (visibility == SupportMessageVisibility.PUBLIC) {
            LocalDateTime now = LocalDateTime.now();
            ticket.setLastAgentMessageAt(now);
            if (ticket.getFirstRespondedAt() == null) ticket.setFirstRespondedAt(now);
            if (ticket.getStatus() != SupportTicketStatus.CLOSED) ticket.setStatus(SupportTicketStatus.WAITING_ON_CUSTOMER);
            ticketRepository.save(ticket);
        }
        recordActivity(ticket, admin, admin.getDisplayName(), request.isInternalNote() ? "INTERNAL_NOTE_ADDED" : "PUBLIC_REPLY_SENT",
                request.isInternalNote() ? "Internal note added." : "Public reply sent to requester.");
        return adminDetail(ticket);
    }

    @Transactional
    public TicketDetail updateAdminTicket(UUID ticketId, UpdateTicketRequest request) {
        User admin = currentAdmin();
        SupportTicket ticket = findTicket(ticketId);
        if (request.getStatus() == SupportTicketStatus.CLOSED) {
            throw new IllegalArgumentException("Closed tickets are managed automatically after the resolved period.");
        }
        if (ticket.getStatus() == SupportTicketStatus.CLOSED) {
            throw new IllegalArgumentException("Closed tickets cannot be changed. Create a follow-up request instead.");
        }
        if (request.getPriority() != null && request.getPriority() != ticket.getPriority()) {
            ticket.setPriority(request.getPriority());
            applySla(ticket, ticket.getCreatedAt() == null ? LocalDateTime.now() : ticket.getCreatedAt());
            recordActivity(ticket, admin, admin.getDisplayName(), "PRIORITY_CHANGED", "Priority changed to " + request.getPriority() + ".");
        }
        if (request.getTicketType() != null && request.getTicketType() != ticket.getTicketType()) {
            ticket.setTicketType(request.getTicketType());
            recordActivity(ticket, admin, admin.getDisplayName(), "TYPE_CHANGED", "Ticket type changed to " + request.getTicketType() + ".");
        }
        if (request.getStatus() != null && request.getStatus() != ticket.getStatus()) {
            SupportTicketStatus previous = ticket.getStatus();
            ticket.setStatus(request.getStatus());
            if (request.getStatus() == SupportTicketStatus.RESOLVED) ticket.setResolvedAt(LocalDateTime.now());
            if (previous == SupportTicketStatus.RESOLVED && request.getStatus() != SupportTicketStatus.RESOLVED) ticket.setResolvedAt(null);
            recordActivity(ticket, admin, admin.getDisplayName(), "STATUS_CHANGED",
                    "Status changed from " + previous + " to " + request.getStatus() + ". " + cleanNullable(request.getReason()));
        }
        ticketRepository.save(ticket);
        return adminDetail(ticket);
    }

    @Transactional(readOnly = true)
    public List<AgentOption> getAssignableAdmins() {
        return userRepository.findActiveSupportAdministrators().stream()
                .map(admin -> AgentOption.builder().userId(admin.getUserId()).displayName(admin.getDisplayName()).build())
                .toList();
    }

    @Transactional(readOnly = true)
    public TicketMetrics getMetrics() {
        LocalDateTime now = LocalDateTime.now();
        return TicketMetrics.builder()
                .openTickets(ticketRepository.countByStatusIn(OPEN_STATUSES))
                .unassignedTickets(ticketRepository.countByAssignedAdminIsNullAndStatusIn(OPEN_STATUSES))
                .criticalTickets(ticketRepository.countByPriorityAndStatusIn(SupportTicketPriority.CRITICAL, OPEN_STATUSES))
                .firstResponseBreaches(ticketRepository.countByFirstResponseDueAtBeforeAndFirstRespondedAtIsNull(now))
                .resolutionBreaches(ticketRepository.countByResolutionDueAtBeforeAndStatusIn(now, OPEN_STATUSES))
                .build();
    }

    /** Closes resolved tickets only after a quiet period, preserving the reopen window. */
    @Scheduled(cron = "${app.support.auto-close-cron:0 15 2 * * *}")
    @Transactional
    public void closeResolvedTickets() {
        LocalDateTime before = LocalDateTime.now().minusDays(Math.max(1, resolvedCloseAfterDays));
        for (SupportTicket ticket : ticketRepository.findResolvedBefore(before)) {
            ticket.setStatus(SupportTicketStatus.CLOSED);
            ticket.setClosedAt(LocalDateTime.now());
            ticketRepository.save(ticket);
            recordActivity(ticket, null, "SYSTEM", "AUTO_CLOSED", "Resolved ticket closed after the configured quiet period.");
        }
    }

    private void addRequesterReply(SupportTicket ticket, User requester, String name, String body) {
        if (ticket.getStatus() == SupportTicketStatus.CLOSED) {
            throw new IllegalArgumentException("This ticket is closed. Please create a new follow-up request.");
        }
        createMessage(ticket, requester, name, SupportMessageAuthorType.REQUESTER, SupportMessageVisibility.PUBLIC, body);
        ticket.setLastRequesterMessageAt(LocalDateTime.now());
        if (ticket.getStatus() == SupportTicketStatus.RESOLVED || ticket.getStatus() == SupportTicketStatus.WAITING_ON_CUSTOMER) {
            ticket.setStatus(SupportTicketStatus.IN_PROGRESS);
            ticket.setResolvedAt(null);
            recordActivity(ticket, requester, name, "REOPENED", "Requester reply reopened the ticket.");
        }
        ticketRepository.save(ticket);
        recordActivity(ticket, requester, name, "REQUESTER_REPLY", "Requester sent a public reply.");
    }

    private TicketDetail adminDetail(SupportTicket ticket) {
        return TicketDetail.builder()
                .ticket(toSummary(ticket))
                .description(ticket.getDescription())
                .contextSummary(ticket.getContextSummary())
                .messages(messageRepository.findByTicket_TicketIdOrderByCreatedAtAsc(ticket.getTicketId()).stream().map(this::toMessage).toList())
                .activity(activityRepository.findByTicket_TicketIdOrderByCreatedAtAsc(ticket.getTicketId()).stream().map(this::toActivity).toList())
                .build();
    }

    private TicketDetail requesterDetail(SupportTicket ticket) {
        return TicketDetail.builder()
                .ticket(toSummary(ticket))
                .description(ticket.getDescription())
                .contextSummary(ticket.getContextSummary())
                .messages(messageRepository.findByTicket_TicketIdAndVisibilityOrderByCreatedAtAsc(ticket.getTicketId(), SupportMessageVisibility.PUBLIC).stream().map(this::toMessage).toList())
                .activity(List.of())
                .build();
    }

    private TicketPage toPage(Page<SupportTicket> tickets) {
        return TicketPage.builder().tickets(tickets.getContent().stream().map(this::toSummary).toList())
                .totalElements(tickets.getTotalElements()).totalPages(tickets.getTotalPages())
                .currentPage(tickets.getNumber()).pageSize(tickets.getSize())
                .hasPreviousPage(tickets.hasPrevious()).hasNextPage(tickets.hasNext()).build();
    }

    private TicketSummary toSummary(SupportTicket ticket) {
        User requester = ticket.getRequester();
        String requesterName = requester == null ? ticket.getExternalRequesterName() : requester.getDisplayName();
        String requesterEmail = requester == null ? ticket.getExternalRequesterEmail() : requester.getUsername();
        String requesterRole = requester == null || requester.getRole() == null ? null : requester.getRole().getName();
        LocalDateTime now = LocalDateTime.now();
        return TicketSummary.builder().ticketId(ticket.getTicketId()).ticketNumber(ticket.getTicketNumber())
                .requesterName(requesterName).requesterEmail(requesterEmail).requesterType(ticket.getRequesterType()).requesterRole(requesterRole)
                .subject(ticket.getSubject()).ticketType(ticket.getTicketType()).category(ticket.getCategory()).priority(ticket.getPriority()).status(ticket.getStatus())
                .assignedAdminId(ticket.getAssignedAdmin() == null ? null : ticket.getAssignedAdmin().getUserId())
                .assignedAdminName(ticket.getAssignedAdmin() == null ? null : ticket.getAssignedAdmin().getDisplayName())
                .relatedResourceType(ticket.getRelatedResourceType()).relatedResourceId(ticket.getRelatedResourceId())
                .createdAt(ticket.getCreatedAt()).updatedAt(ticket.getUpdatedAt()).firstResponseDueAt(ticket.getFirstResponseDueAt()).resolutionDueAt(ticket.getResolutionDueAt())
                .firstResponseBreached(ticket.getFirstRespondedAt() == null && ticket.getFirstResponseDueAt() != null && ticket.getFirstResponseDueAt().isBefore(now))
                .resolutionBreached(ticket.getResolutionDueAt() != null && ticket.getResolutionDueAt().isBefore(now) && OPEN_STATUSES.contains(ticket.getStatus())).build();
    }

    private TicketMessage toMessage(SupportTicketMessage message) {
        return TicketMessage.builder().messageId(message.getMessageId()).authorName(message.getAuthorName()).authorType(message.getAuthorType())
                .visibility(message.getVisibility()).body(message.getBody()).createdAt(message.getCreatedAt()).build();
    }

    private TicketActivity toActivity(SupportTicketActivity activity) {
        return TicketActivity.builder().activityId(activity.getActivityId()).actorName(activity.getActorName()).action(activity.getAction())
                .details(activity.getDetails()).createdAt(activity.getCreatedAt()).build();
    }

    private void createMessage(SupportTicket ticket, User author, String name, SupportMessageAuthorType authorType,
                               SupportMessageVisibility visibility, String body) {
        messageRepository.save(SupportTicketMessage.builder().ticket(ticket).author(author).authorName(name)
                .authorType(authorType).visibility(visibility).body(body).build());
    }

    private void recordActivity(SupportTicket ticket, User actor, String actorName, String action, String details) {
        activityRepository.save(SupportTicketActivity.builder().ticket(ticket).actor(actor).actorName(actorName)
                .action(action).details(details == null ? null : details.trim()).build());
    }

    private void applySla(SupportTicket ticket, LocalDateTime from) {
        int firstResponseHours = switch (ticket.getPriority()) {
            case CRITICAL -> 1; case HIGH -> 4; case NORMAL -> 8; case LOW -> 24;
        };
        int resolutionHours = switch (ticket.getPriority()) {
            case CRITICAL -> 8; case HIGH -> 24; case NORMAL -> 72; case LOW -> 120;
        };
        ticket.setFirstResponseDueAt(from.plusHours(firstResponseHours));
        ticket.setResolutionDueAt(from.plusHours(resolutionHours));
    }

    private SupportTicketPriority defaultPriority(SupportTicketCategory category) {
        return category == SupportTicketCategory.ACCOUNT_ACCESS ? SupportTicketPriority.HIGH : SupportTicketPriority.NORMAL;
    }

    private SupportTicket findTicket(UUID ticketId) {
        return ticketRepository.findById(ticketId).orElseThrow(() -> new NotFoundException("Support ticket not found."));
    }

    private SupportTicket requireExternalAccess(UUID ticketId, String accessToken) {
        SupportTicket ticket = findTicket(ticketId);
        if (ticket.getRequesterType() != SupportRequesterType.EXTERNAL_CONTACT
                || accessToken == null || !Objects.equals(ticket.getExternalAccessToken(), accessToken.trim())) {
            throw new IllegalArgumentException("This private support link is invalid or no longer available.");
        }
        return ticket;
    }

    private void assertRequester(SupportTicket ticket, User requester) {
        if (ticket.getRequester() == null || !ticket.getRequester().getUserId().equals(requester.getUserId())) {
            throw new UnauthorizedException("You are not allowed to access this support ticket.");
        }
    }

    private User currentUser() {
        UUID userId = SecurityUtils.getCurrentUserId();
        if (userId != null) return userRepository.findById(userId).orElseThrow(() -> new UnauthorizedException("Current user is not available."));
        String username = SecurityUtils.getCurrentUsername();
        if (username != null) return userRepository.findByUsername(username).orElseThrow(() -> new UnauthorizedException("Current user is not available."));
        throw new UnauthorizedException("Authentication is required.");
    }

    private User currentAdmin() {
        User user = currentUser();
        if (!isSupportAdmin(user)) throw new UnauthorizedException("Administrator access is required.");
        return user;
    }

    private User findSupportAdmin(UUID userId) {
        User user = userRepository.findById(userId).orElseThrow(() -> new NotFoundException("Administrator not found."));
        if (!user.isActive() || !isSupportAdmin(user)) throw new IllegalArgumentException("Tickets can only be assigned to an active administrator.");
        return user;
    }

    private boolean isSupportAdmin(User user) {
        return user.isAdmin() || (user.getRole() != null && "ADMIN".equalsIgnoreCase(user.getRole().getName()));
    }

    private void requireCustomerRole(User user) {
        String role = user.getRole() == null ? "" : user.getRole().getName();
        if (!"OWNER".equalsIgnoreCase(role) && !"TENANT".equalsIgnoreCase(role)) {
            throw new UnauthorizedException("Only owners and tenants can create customer support tickets.");
        }
    }

    private PageRequest pageRequest(int page, int size) {
        return PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by(Sort.Direction.DESC, "updatedAt"));
    }

    private void sendEmailSafely(String email, String subject, String body) {
        try {
            notificationService.sendEmail(email, subject, body);
        } catch (Exception exception) {
            log.warn("Support email could not be delivered to {}: {}", email, exception.getMessage());
        }
    }

    private String clean(String value) {
        if (value == null || value.trim().isEmpty()) throw new IllegalArgumentException("A required support field is missing.");
        return value.trim();
    }

    private String cleanNullable(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    public Map<String, Object> success(Object data) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("data", data);
        response.put("timestamp", LocalDateTime.now());
        return response;
    }
}
