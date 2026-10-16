package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.SubscriptionPayment;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import com.krunity.HostelManagment.enums.PaymentStatus;

@Repository
public interface SubscriptionPaymentRepository extends JpaRepository<SubscriptionPayment, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT payment FROM SubscriptionPayment payment WHERE payment.providerOrderId = :orderId")
    Optional<SubscriptionPayment> findByProviderOrderIdForUpdate(@Param("orderId") String orderId);

    Optional<SubscriptionPayment> findByTransitionIdAndStatus(UUID transitionId, PaymentStatus status);

    Optional<SubscriptionPayment> findByPaymentReference(String paymentReference);

    Page<SubscriptionPayment> findByOwnerSubscription_Owner_UserIdOrderByCreatedAtDesc(UUID ownerId, Pageable pageable);

    List<SubscriptionPayment> findByStatusAndPaidAtAfter(PaymentStatus status, LocalDateTime from);
}
