package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.MfaOtpChallenge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface MfaOtpChallengeRepository extends JpaRepository<MfaOtpChallenge, UUID> {
    List<MfaOtpChallenge> findByUserIdAndExpiryTimeAfter(UUID userId, LocalDateTime now);
    void deleteByUserId(UUID userId);
    void deleteByExpiryTimeBefore(LocalDateTime cutoff);
}
