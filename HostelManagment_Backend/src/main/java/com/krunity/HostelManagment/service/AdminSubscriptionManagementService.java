package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.SubscriptionAssignmentDto;
import com.krunity.HostelManagment.dto.SubscriptionAuditDto;
import com.krunity.HostelManagment.enums.SubscriptionStatus;
import com.krunity.HostelManagment.model.OwnerSubscription;
import com.krunity.HostelManagment.model.SubscriptionAuditTrail;
import com.krunity.HostelManagment.model.SubscriptionPendingTransition;
import com.krunity.HostelManagment.repository.OwnerSubscriptionRepository;
import com.krunity.HostelManagment.repository.SubscriptionAuditTrailRepository;
import com.krunity.HostelManagment.repository.SubscriptionPendingTransitionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Read model for the admin subscription assignment and lifecycle workspaces. */
@Service
@Transactional(readOnly = true)
public class AdminSubscriptionManagementService {
    // The subscription audit feature did not exist before 2000; fixed typed bounds avoid
    // PostgreSQL being asked to infer the type of a null timestamp query parameter.
    private static final LocalDateTime MIN_AUDIT_TIMESTAMP = LocalDateTime.of(2000, 1, 1, 0, 0);
    private static final LocalDateTime MAX_AUDIT_TIMESTAMP = LocalDateTime.of(10_000, 1, 1, 0, 0);

    private final OwnerSubscriptionRepository subscriptionRepository;
    private final SubscriptionPendingTransitionRepository pendingTransitionRepository;
    private final SubscriptionAuditTrailRepository auditTrailRepository;

    public AdminSubscriptionManagementService(OwnerSubscriptionRepository subscriptionRepository,
                                              SubscriptionPendingTransitionRepository pendingTransitionRepository,
                                              SubscriptionAuditTrailRepository auditTrailRepository) {
        this.subscriptionRepository = subscriptionRepository;
        this.pendingTransitionRepository = pendingTransitionRepository;
        this.auditTrailRepository = auditTrailRepository;
    }

    public SubscriptionAssignmentDto.SubscriptionListResponse listSubscriptions(
            String search, UUID planId, SubscriptionStatus status, String billingCycle, Pageable pageable) {
        Page<OwnerSubscription> page = subscriptionRepository.searchForAdmin(
                normalize(search), planId, status, normalize(billingCycle), pageable);
        List<UUID> ids = page.getContent().stream().map(OwnerSubscription::getOwnerSubscriptionId).toList();
        Map<UUID, SubscriptionPendingTransition> pendingBySubscription = ids.isEmpty() ? Map.of()
                : pendingTransitionRepository.findOpenByOwnerSubscriptionIds(ids).stream()
                .collect(Collectors.toMap(
                        transition -> transition.getOwnerSubscription().getOwnerSubscriptionId(),
                        Function.identity(),
                        (first, ignored) -> first
                ));

        return SubscriptionAssignmentDto.SubscriptionListResponse.builder()
                .subscriptions(page.getContent().stream()
                        .map(subscription -> toSummary(subscription, pendingBySubscription.get(subscription.getOwnerSubscriptionId())))
                        .toList())
                .totalElements(Math.toIntExact(page.getTotalElements()))
                .totalPages(page.getTotalPages()).currentPage(page.getNumber()).pageSize(page.getSize())
                .hasNextPage(page.hasNext()).hasPreviousPage(page.hasPrevious()).build();
    }

    public SubscriptionAuditDto.AuditTrailResponse listActivity(
            UUID ownerId, UUID subscriptionId, String transitionType, String actor,
            LocalDate fromDate, LocalDate toDate, String search, Pageable pageable) {
        Page<SubscriptionAuditTrail> page = auditTrailRepository.searchForAdmin(
                ownerId, subscriptionId, normalize(transitionType), normalize(actor),
                fromDate == null ? MIN_AUDIT_TIMESTAMP : fromDate.atStartOfDay(),
                toDate == null ? MAX_AUDIT_TIMESTAMP : toDate.plusDays(1).atStartOfDay(),
                normalize(search), pageable);
        return SubscriptionAuditDto.AuditTrailResponse.builder()
                .events(page.getContent().stream().map(this::toAuditEvent).toList())
                .totalElements(Math.toIntExact(page.getTotalElements()))
                .totalPages(page.getTotalPages()).currentPage(page.getNumber()).pageSize(page.getSize())
                .hasNextPage(page.hasNext()).hasPreviousPage(page.hasPrevious()).build();
    }

    public SubscriptionAuditDto.AuditTrailResponse toAuditResponse(Page<SubscriptionAuditTrail> page) {
        return SubscriptionAuditDto.AuditTrailResponse.builder()
                .events(page.getContent().stream().map(this::toAuditEvent).toList())
                .totalElements(Math.toIntExact(page.getTotalElements()))
                .totalPages(page.getTotalPages()).currentPage(page.getNumber()).pageSize(page.getSize())
                .hasNextPage(page.hasNext()).hasPreviousPage(page.hasPrevious()).build();
    }

    private SubscriptionAssignmentDto.SubscriptionSummary toSummary(
            OwnerSubscription subscription, SubscriptionPendingTransition pendingTransition) {
        return SubscriptionAssignmentDto.SubscriptionSummary.builder()
                .subscriptionId(subscription.getOwnerSubscriptionId()).ownerId(subscription.getOwner().getUserId())
                .ownerName(subscription.getOwner().getDisplayName()).planName(subscription.getVersion().getPlan().getPlanName())
                .versionId(subscription.getVersion().getVersionId()).status(subscription.getStatus().name())
                .pricePaid(subscription.getPricePaid()).billingCycle(subscription.getBillingCycle())
                .startDate(toDate(subscription.getStartDate())).endDate(toDate(subscription.getEndDate()))
                .nextRenewalDate(subscription.getNextRenewalDate()).autoRenew(Boolean.TRUE.equals(subscription.getAutoRenew()))
                .pendingTransitionType(pendingTransition == null ? null : pendingTransition.getTransitionType())
                .pendingTargetPlanName(pendingTransition == null ? null : pendingTransition.getToVersion().getPlan().getPlanName())
                .createdAt(subscription.getCreatedAt()).build();
    }

    private SubscriptionAuditDto.AuditEventDto toAuditEvent(SubscriptionAuditTrail audit) {
        return SubscriptionAuditDto.AuditEventDto.builder().auditId(audit.getAuditId())
                .subscriptionId(audit.getOwnerSubscription().getOwnerSubscriptionId()).ownerId(audit.getOwner().getUserId())
                .ownerName(audit.getOwner().getDisplayName()).transitionType(audit.getTransitionType())
                .fromPlanName(audit.getFromVersion() == null ? null : audit.getFromVersion().getPlan().getPlanName())
                .toPlanName(audit.getToVersion().getPlan().getPlanName()).fromPrice(audit.getFromPrice())
                .toPrice(audit.getToPrice()).proratedAmount(audit.getProratedAmount()).reason(audit.getReason())
                .actor(audit.getActor()).timestamp(audit.getCreatedAt()).build();
    }

    private LocalDate toDate(LocalDateTime value) {
        return value == null ? null : value.toLocalDate();
    }

    private String normalize(String value) {
        // Repository queries use an empty string for an omitted text filter so PostgreSQL
        // always receives a text parameter before applying LOWER or UPPER.
        return value == null || value.isBlank() ? "" : value.trim();
    }
}
