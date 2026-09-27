package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.Hostel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.List;

@Repository
public interface HostelRepository extends JpaRepository<Hostel, UUID> {

    int deleteByHostelIdAndOwner_UserId(UUID hostelId, UUID ownerId);

    Hostel findByHostelIdAndOwner_UserId(UUID hostelId, UUID ownerId);

    List<Hostel> findByOwner_UserId(UUID ownerId);
    
    boolean existsByHostelNameAndOwner_UserId(String hostelName, UUID ownerId);
    
    // Admin analytics queries
    @Query("SELECT h FROM Hostel h WHERE h.createdAt > :sevenDaysAgo")
    List<Hostel> findByCreatedAtAfter(@Param("sevenDaysAgo") LocalDateTime sevenDaysAgo);
    
    @Query("SELECT h FROM Hostel h WHERE h.createdAt BETWEEN :dayStart AND :dayEnd")
    List<Hostel> findByCreatedAtBetween(@Param("dayStart") LocalDateTime dayStart, @Param("dayEnd") LocalDateTime dayEnd);
}
