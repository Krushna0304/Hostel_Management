package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.Role;
import com.krunity.HostelManagment.model.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByUsername(String username);
    boolean existsByUsername(String username);
    Optional<User> findByUsernameAndRole(String username, Role role);
    boolean existsByPhoneNumber(String phoneNumber);
    
    // Admin analytics queries
    @Query("SELECT u FROM User u WHERE u.role.name = :roleName AND u.isAdmin = false")
    List<User> findByRole_NameAndIsAdminFalse(@Param("roleName") String roleName);
    
    @Query("SELECT u FROM User u WHERE u.role.name = :roleName AND u.isActive = true AND u.isAdmin = false")
    List<User> findByRole_NameAndIsActiveTrueAndIsAdminFalse(@Param("roleName") String roleName);
    
    @Query("SELECT u FROM User u WHERE u.isActive = true")
    List<User> findByIsActiveTrue();

    @Query("SELECT COUNT(u) FROM User u WHERE u.isActive = true")
    long countAllActiveUsers();

    @Query("""
        SELECT COUNT(u) FROM User u
        WHERE u.role.name = :roleName
          AND u.isActive = true
          AND u.isAdmin = false
        """)
    long countActiveByRoleNameAndIsAdminFalse(@Param("roleName") String roleName);

    @Query(value = """
        SELECT CAST(u.created_at AS DATE), COUNT(*)
        FROM users u
        JOIN roles r ON r.role_id = u.role_id
        WHERE r.name = :roleName
          AND u.created_at >= :fromDate
          AND u.created_at < :toDate
        GROUP BY CAST(u.created_at AS DATE)
        ORDER BY CAST(u.created_at AS DATE)
        """, nativeQuery = true)
    List<Object[]> countDailyByRoleNameBetween(
            @Param("roleName") String roleName,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate);
    
    @Query("SELECT u FROM User u WHERE u.role.name = :roleName AND u.createdAt > :sevenDaysAgo")
    List<User> findByRole_NameAndCreatedAtAfter(@Param("roleName") String roleName, @Param("sevenDaysAgo") LocalDateTime sevenDaysAgo);
    
    @Query("SELECT u FROM User u WHERE u.role.name = :roleName AND u.createdAt BETWEEN :dayStart AND :dayEnd")
    List<User> findByRole_NameAndCreatedAtBetween(@Param("roleName") String roleName, @Param("dayStart") LocalDateTime dayStart, @Param("dayEnd") LocalDateTime dayEnd);

    /**
     * Admin tenant search. Ownership is intentionally derived from a live room
     * allotment instead of a historical agreement, so former tenants remain independent.
     */
    @Query("""
        SELECT u FROM User u
        WHERE u.role.name = 'TENANT'
          AND u.isAdmin = false
          AND (:search = ''
               OR LOWER(u.displayName) LIKE CONCAT('%', LOWER(:search), '%')
               OR LOWER(u.username) LIKE CONCAT('%', LOWER(:search), '%')
               OR u.phoneNumber LIKE CONCAT('%', :search, '%'))
          AND (:accountStatus = ''
               OR (:accountStatus = 'ACTIVE' AND u.isActive = true)
               OR (:accountStatus = 'SUSPENDED' AND u.isActive = false))
          AND (:association = 'ALL'
               OR (:association = 'OWNER_LINKED' AND EXISTS (
                   SELECT a.allotmentId FROM RoomAllotment a
                   WHERE a.tenant.userId = u.userId
                     AND a.roomAllotmentStatus IN :liveStatuses
               ))
               OR (:association = 'INDEPENDENT' AND NOT EXISTS (
                   SELECT a.allotmentId FROM RoomAllotment a
                   WHERE a.tenant.userId = u.userId
                     AND a.roomAllotmentStatus IN :liveStatuses
               )))
          AND (:ownerId IS NULL OR EXISTS (
              SELECT a.allotmentId FROM RoomAllotment a
              WHERE a.tenant.userId = u.userId
                AND a.roomAllotmentStatus IN :liveStatuses
                AND a.room.hostel.owner.userId = :ownerId
          ))
        """)
    Page<User> findAdminTenants(
            @Param("search") String search,
            @Param("accountStatus") String accountStatus,
            @Param("association") String association,
            @Param("ownerId") UUID ownerId,
            @Param("liveStatuses") java.util.Collection<com.krunity.HostelManagment.enums.RoomAllotmentStatus> liveStatuses,
            Pageable pageable);

    @Query("""
        SELECT u FROM User u
        WHERE u.isActive = true
          AND (u.isAdmin = true OR UPPER(u.role.name) = 'ADMIN')
        ORDER BY u.displayName ASC
        """)
    List<User> findActiveSupportAdministrators();

    /**
     * Platform-wide account directory. This deliberately includes administrator
     * accounts; callers are protected by the admin-only controller endpoint.
     */
    @Query("""
        SELECT u FROM User u
        WHERE (:search = ''
               OR LOWER(u.displayName) LIKE CONCAT('%', LOWER(:search), '%')
               OR LOWER(u.username) LIKE CONCAT('%', LOWER(:search), '%')
               OR u.phoneNumber LIKE CONCAT('%', :search, '%'))
          AND (:role = '' OR UPPER(u.role.name) = :role)
          AND (:accountStatus = ''
               OR (:accountStatus = 'ACTIVE' AND u.isActive = true)
               OR (:accountStatus = 'SUSPENDED' AND u.isActive = false))
        """)
    Page<User> findAdminUsers(
            @Param("search") String search,
            @Param("role") String role,
            @Param("accountStatus") String accountStatus,
            Pageable pageable);

    /** Locks active admin rows while checking that at least one remains enabled. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT u FROM User u
        LEFT JOIN FETCH u.role r
        WHERE u.isActive = true
          AND (u.isAdmin = true OR UPPER(r.name) = 'ADMIN')
        """)
    List<User> findActiveAdministratorsForUpdate();
    
    // ─── Admin Report Queries (Optimized) ────────────────────────────────────
    
    /**
     * Count users by role name excluding admins
     */
    @Query("SELECT COUNT(u) FROM User u WHERE u.role.name = :roleName AND u.isAdmin = false")
    long countByRoleNameAndIsAdminFalse(@Param("roleName") String roleName);
    
    /**
     * Count active users excluding admins
     */
    @Query("SELECT COUNT(u) FROM User u WHERE u.isActive = true AND u.isAdmin = false")
    long countByIsActiveTrueAndIsAdminFalse();
    
    /**
     * Count admin users
     */
    @Query("SELECT COUNT(u) FROM User u WHERE u.isAdmin = true")
    long countByIsAdminTrue();
    
    /**
     * Count new users by role within date range
     */
    @Query("SELECT COUNT(u) FROM User u WHERE u.role.name = :roleName " +
           "AND u.createdAt >= :dateFrom AND u.createdAt <= :dateTo")
    long countByRoleNameAndCreatedAtBetween(
            @Param("roleName") String roleName,
            @Param("dateFrom") LocalDateTime dateFrom,
            @Param("dateTo") LocalDateTime dateTo);
    
    /**
     * Get monthly user growth data
     */
    @Query("SELECT u FROM User u WHERE u.createdAt >= :dateFrom AND u.createdAt <= :dateTo " +
           "AND u.isAdmin = false ORDER BY u.createdAt ASC")
    List<User> findByCreatedAtBetween(
            @Param("dateFrom") LocalDateTime dateFrom,
            @Param("dateTo") LocalDateTime dateTo);
}

