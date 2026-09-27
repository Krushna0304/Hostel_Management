package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.OwnerSubscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface OwnerSubscriptionRepository extends JpaRepository<OwnerSubscription, UUID> {
    
    Optional<OwnerSubscription> findByOwner_UserIdAndIsActiveTrue(UUID ownerId);
    
    boolean existsByOwner_UserIdAndIsActiveTrue(UUID ownerId);
    
    // Admin analytics queries
    @Query("SELECT s FROM OwnerSubscription s WHERE s.isActive = true")
    List<OwnerSubscription> findByIsActiveTrue();
    
    @Query("SELECT s FROM OwnerSubscription s WHERE s.isActive = false OR (s.endDate IS NOT NULL AND s.endDate < :now)")
    List<OwnerSubscription> findByIsActiveFalseOrEndDateBefore(@Param("now") LocalDateTime now);
}
