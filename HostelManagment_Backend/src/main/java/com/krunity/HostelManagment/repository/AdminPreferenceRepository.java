package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.AdminPreference;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AdminPreferenceRepository extends JpaRepository<AdminPreference, UUID> {
    Optional<AdminPreference> findByUser_UserId(UUID userId);
}
