package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.SystemMaintenanceAudit;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SystemMaintenanceAuditRepository extends JpaRepository<SystemMaintenanceAudit, UUID> {
    List<SystemMaintenanceAudit> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
