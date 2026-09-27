package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.Hostel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AdminHostelRepository extends JpaRepository<Hostel, UUID> {

    // Find hostels by admin status
    List<Hostel> findByAdminStatus(String status);

    // Find hostels by owner
    List<Hostel> findByOwner_UserId(UUID ownerId);

    // Find hostels by owner and admin status
    List<Hostel> findByOwner_UserIdAndAdminStatus(UUID ownerId, String status);

    // Count hostels by admin status
    Long countByAdminStatus(String status);

    // Count hostels by owner and admin status
    Long countByOwner_UserIdAndAdminStatus(UUID ownerId, String status);

    // Search hostels by name or address (for search functionality)
    @Query("SELECT h FROM Hostel h WHERE " +
            "LOWER(h.hostelName) LIKE CONCAT('%', LOWER(:search), '%') OR " +
            "LOWER(h.hostelAddress) LIKE CONCAT('%', LOWER(:search), '%') OR " +
            "LOWER(h.owner.displayName) LIKE CONCAT('%', LOWER(:search), '%')")
    List<Hostel> searchHostels(@Param("search") String search);

    // Search by owner and status
    @Query("SELECT h FROM Hostel h WHERE " +
            "(LOWER(h.hostelName) LIKE CONCAT('%', LOWER(:search), '%') OR " +
            "LOWER(h.hostelAddress) LIKE CONCAT('%', LOWER(:search), '%') OR " +
            "LOWER(h.owner.displayName) LIKE CONCAT('%', LOWER(:search), '%')) AND " +
            "h.adminStatus = :status")
    List<Hostel> searchHostelsByStatus(@Param("search") String search, @Param("status") String status);

    // Complex filtering query - handle null parameters properly
    @Query("SELECT h FROM Hostel h WHERE " +
            "(:search IS NULL OR :search = '' OR " +
            "LOWER(h.hostelName) LIKE CONCAT('%', LOWER(:search), '%') OR " +
            "LOWER(h.hostelAddress) LIKE CONCAT('%', LOWER(:search), '%') OR " +
            "LOWER(h.owner.displayName) LIKE CONCAT('%', LOWER(:search), '%')) AND " +
            "(:status IS NULL OR :status = '' OR h.adminStatus = :status) AND " +
            "(:ownerId IS NULL OR h.owner.userId = :ownerId)")
    List<Hostel> filterHostels(
            @Param("search") String search,
            @Param("status") String status,
            @Param("ownerId") UUID ownerId);

    // Get all hostels with all status values
    @Query("SELECT h FROM Hostel h ORDER BY h.createdAt DESC")
    List<Hostel> findAllOrderByCreatedAtDesc();
}
