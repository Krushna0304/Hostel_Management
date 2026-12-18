package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.CashPaymentAllocation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CashPaymentAllocationRepository extends JpaRepository<CashPaymentAllocation, UUID> {
    List<CashPaymentAllocation> findByIntent_IntentId(UUID intentId);
}
