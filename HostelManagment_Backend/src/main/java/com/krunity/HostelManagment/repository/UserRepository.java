package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.Role;
import com.krunity.HostelManagment.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
    
    @Query("SELECT u FROM User u WHERE u.role.name = :roleName AND u.createdAt > :sevenDaysAgo")
    List<User> findByRole_NameAndCreatedAtAfter(@Param("roleName") String roleName, @Param("sevenDaysAgo") LocalDateTime sevenDaysAgo);
    
    @Query("SELECT u FROM User u WHERE u.role.name = :roleName AND u.createdAt BETWEEN :dayStart AND :dayEnd")
    List<User> findByRole_NameAndCreatedAtBetween(@Param("roleName") String roleName, @Param("dayStart") LocalDateTime dayStart, @Param("dayEnd") LocalDateTime dayEnd);
}
