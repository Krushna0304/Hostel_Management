package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.MfaAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface MfaAuditEventRepository extends JpaRepository<MfaAuditEvent, UUID> {
    List<MfaAuditEvent> findByUserIdAndCreatedAtAfterOrderByCreatedAtDesc(UUID userId, LocalDateTime after);
    List<MfaAuditEvent> findByUserIdOrderByCreatedAtDesc(UUID userId);
}
