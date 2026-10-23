package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.SecurityAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface SecurityAuditEventRepository extends JpaRepository<SecurityAuditEvent, UUID>,
        JpaSpecificationExecutor<SecurityAuditEvent> {}
