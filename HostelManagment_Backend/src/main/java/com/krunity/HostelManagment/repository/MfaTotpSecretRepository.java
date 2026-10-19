package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.MfaTotpSecret;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface MfaTotpSecretRepository extends JpaRepository<MfaTotpSecret, UUID> {
    Optional<MfaTotpSecret> findByUserId(UUID userId);
    void deleteByUserId(UUID userId);
}
