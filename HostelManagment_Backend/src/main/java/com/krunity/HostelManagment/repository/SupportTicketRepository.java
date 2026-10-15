package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.enums.SupportRequesterType;
import com.krunity.HostelManagment.enums.SupportTicketCategory;
import com.krunity.HostelManagment.enums.SupportTicketPriority;
import com.krunity.HostelManagment.enums.SupportTicketStatus;
import com.krunity.HostelManagment.model.SupportTicket;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.UUID;

public interface SupportTicketRepository extends JpaRepository<SupportTicket, UUID> {

    @Query("""
        SELECT t FROM SupportTicket t
        LEFT JOIN t.requester requester
        LEFT JOIN t.assignedAdmin assignee
        WHERE (:search = ''
               OR LOWER(t.ticketNumber) LIKE CONCAT('%', LOWER(:search), '%')
               OR LOWER(t.subject) LIKE CONCAT('%', LOWER(:search), '%')
               OR LOWER(COALESCE(t.externalRequesterName, '')) LIKE CONCAT('%', LOWER(:search), '%')
               OR LOWER(COALESCE(requester.displayName, '')) LIKE CONCAT('%', LOWER(:search), '%'))
          AND (:status IS NULL OR t.status = :status)
          AND (:priority IS NULL OR t.priority = :priority)
          AND (:category IS NULL OR t.category = :category)
          AND (:requesterType IS NULL OR t.requesterType = :requesterType)
          AND (:assignedAdminId IS NULL OR assignee.userId = :assignedAdminId)
        """)
    Page<SupportTicket> findAdminTickets(
            @Param("search") String search,
            @Param("status") SupportTicketStatus status,
            @Param("priority") SupportTicketPriority priority,
            @Param("category") SupportTicketCategory category,
            @Param("requesterType") SupportRequesterType requesterType,
            @Param("assignedAdminId") UUID assignedAdminId,
            Pageable pageable);

    Page<SupportTicket> findByRequester_UserIdOrderByUpdatedAtDesc(UUID requesterId, Pageable pageable);

    long countByStatusIn(Collection<SupportTicketStatus> statuses);

    long countByPriorityAndStatusIn(SupportTicketPriority priority, Collection<SupportTicketStatus> statuses);

    long countByAssignedAdminIsNullAndStatusIn(Collection<SupportTicketStatus> statuses);

    long countByFirstResponseDueAtBeforeAndFirstRespondedAtIsNull(LocalDateTime now);

    long countByResolutionDueAtBeforeAndStatusIn(LocalDateTime now, Collection<SupportTicketStatus> statuses);

    @Query("""
        SELECT t FROM SupportTicket t
        WHERE t.status = com.krunity.HostelManagment.enums.SupportTicketStatus.RESOLVED
          AND t.resolvedAt < :before
        """)
    java.util.List<SupportTicket> findResolvedBefore(@Param("before") LocalDateTime before);
}
