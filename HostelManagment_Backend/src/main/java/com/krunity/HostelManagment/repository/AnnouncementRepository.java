package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.Announcement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AnnouncementRepository extends JpaRepository<Announcement, UUID> {
    
    List<Announcement> findByHostel_HostelIdOrderByCreatedAtDesc(UUID hostelId);
    
    List<Announcement> findByHostel_HostelIdAndHostel_Owner_UserIdOrderByCreatedAtDesc(UUID hostelId, UUID ownerId);
}
