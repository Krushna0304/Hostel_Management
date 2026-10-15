package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.ExternalSupportRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface ExternalSupportRequestRepository extends JpaRepository<ExternalSupportRequest, UUID> {
    Optional<ExternalSupportRequest> findByVerificationToken(String verificationToken);
    long countByEmailIgnoreCaseAndCreatedAtAfter(String email, LocalDateTime createdAt);
}
