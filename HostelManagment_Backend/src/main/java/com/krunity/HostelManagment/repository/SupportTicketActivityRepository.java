package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.SupportTicketActivity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SupportTicketActivityRepository extends JpaRepository<SupportTicketActivity, UUID> {
    List<SupportTicketActivity> findByTicket_TicketIdOrderByCreatedAtAsc(UUID ticketId);
}
