package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.TenantAccountAudit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TenantAccountAuditRepository extends JpaRepository<TenantAccountAudit, UUID> {
    List<TenantAccountAudit> findByTenant_UserIdOrderByCreatedAtDesc(UUID tenantId);
}
