package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.CashPaymentIntent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CashPaymentIntentRepository extends JpaRepository<CashPaymentIntent, UUID> {
    Optional<CashPaymentIntent> findByIdempotencyKey(String idempotencyKey);
}
