package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.enums.SupportMessageVisibility;
import com.krunity.HostelManagment.model.SupportTicketMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SupportTicketMessageRepository extends JpaRepository<SupportTicketMessage, UUID> {
    List<SupportTicketMessage> findByTicket_TicketIdOrderByCreatedAtAsc(UUID ticketId);
    List<SupportTicketMessage> findByTicket_TicketIdAndVisibilityOrderByCreatedAtAsc(UUID ticketId, SupportMessageVisibility visibility);
}
