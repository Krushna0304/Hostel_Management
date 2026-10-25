package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.MfaTotpSecret;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface MfaTotpSecretRepository extends JpaRepository<MfaTotpSecret, UUID> {
    Optional<MfaTotpSecret> findByUserId(UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT secret FROM MfaTotpSecret secret WHERE secret.userId = :userId")
    Optional<MfaTotpSecret> findByUserIdForUpdate(@Param("userId") UUID userId);

    void deleteByUserId(UUID userId);
}
