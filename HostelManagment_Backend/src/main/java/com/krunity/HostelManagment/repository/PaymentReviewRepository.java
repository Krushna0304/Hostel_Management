package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.PaymentReview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PaymentReviewRepository extends JpaRepository<PaymentReview, UUID> {
    Optional<PaymentReview> findBySourceTypeAndSourceId(String sourceType, UUID sourceId);
}
