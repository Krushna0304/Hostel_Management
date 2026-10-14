package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.SubscriptionInvoice;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface SubscriptionInvoiceRepository extends JpaRepository<SubscriptionInvoice, UUID> {

    Optional<SubscriptionInvoice> findByPayment_PaymentId(UUID paymentId);

    Page<SubscriptionInvoice> findByOwnerSubscription_Owner_UserIdOrderByCreatedAtDesc(UUID ownerId, Pageable pageable);

    Optional<SubscriptionInvoice> findByInvoiceIdAndOwnerSubscription_Owner_UserId(UUID invoiceId, UUID ownerId);
}
