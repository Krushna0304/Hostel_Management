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

    // Owner operations
    int deleteByHostelIdAndOwner_UserId(UUID hostelId, UUID ownerId);

    Hostel findByHostelIdAndOwner_UserId(UUID hostelId, UUID ownerId);

    List<Hostel> findByOwner_UserId(UUID ownerId);

    boolean existsByHostelNameAndOwner_UserId(String hostelName, UUID ownerId);

    // Admin operations
    List<Hostel> findByAdminStatus(String status);

    List<Hostel> findByOwner_UserIdAndAdminStatus(UUID ownerId, String status);

    Long countByAdminStatus(String status);

    Long countByOwner_UserIdAndAdminStatus(UUID ownerId, String status);

    // Admin search
    @Query("""
        SELECT h FROM Hostel h
        WHERE LOWER(h.hostelName) LIKE CONCAT('%', LOWER(:search), '%')
           OR LOWER(h.hostelAddress) LIKE CONCAT('%', LOWER(:search), '%')
           OR LOWER(h.owner.displayName) LIKE CONCAT('%', LOWER(:search), '%')
        """)
    List<Hostel> searchHostels(@Param("search") String search);

    @Query("""
        SELECT h FROM Hostel h
        WHERE (
            LOWER(h.hostelName) LIKE CONCAT('%', LOWER(:search), '%')
            OR LOWER(h.hostelAddress) LIKE CONCAT('%', LOWER(:search), '%')
            OR LOWER(h.owner.displayName) LIKE CONCAT('%', LOWER(:search), '%')
        )
        AND h.adminStatus = :status
        """)
    List<Hostel> searchHostelsByStatus(
            @Param("search") String search,
            @Param("status") String status
    );

    @Query("""
        SELECT h FROM Hostel h
        WHERE (:search IS NULL OR :search = '' OR
            LOWER(h.hostelName) LIKE CONCAT('%', LOWER(:search), '%')
            OR LOWER(h.hostelAddress) LIKE CONCAT('%', LOWER(:search), '%')
            OR LOWER(h.owner.displayName) LIKE CONCAT('%', LOWER(:search), '%'))
        AND (:status IS NULL OR :status = '' OR h.adminStatus = :status)
        AND (:ownerId IS NULL OR h.owner.userId = :ownerId)
        """)
    List<Hostel> filterHostels(
            @Param("search") String search,
            @Param("status") String status,
            @Param("ownerId") UUID ownerId
    );

    List<Hostel> findAllByOrderByCreatedAtDesc();

    // Analytics
    List<Hostel> findByCreatedAtAfter(LocalDateTime sevenDaysAgo);

    List<Hostel> findByCreatedAtBetween(
            LocalDateTime dayStart,
            LocalDateTime dayEnd
    );

    @Query(value = """
        SELECT CAST(h.created_at AS DATE), COUNT(*)
        FROM hostels h
        WHERE h.created_at >= :fromDate
          AND h.created_at < :toDate
        GROUP BY CAST(h.created_at AS DATE)
        ORDER BY CAST(h.created_at AS DATE)
        """, nativeQuery = true)
    List<Object[]> countDailyCreatedBetween(
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate);
}