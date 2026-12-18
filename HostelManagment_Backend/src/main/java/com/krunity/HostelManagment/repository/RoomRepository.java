package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.dto.RoomAvailabilityResponse;
import com.krunity.HostelManagment.enums.RoomAllotmentStatus;
import com.krunity.HostelManagment.enums.RoomType;
import com.krunity.HostelManagment.model.Room;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.UUID;
import java.util.List;
public interface RoomRepository extends JpaRepository<Room, UUID> {
    int deleteByRoomId(UUID roomId);
    @Query("SELECT COUNT(r) FROM Room r WHERE r.availableBeds < r.totalBeds")
    long countOccupiedRooms();

    List<Room> findByHostel_HostelIdAndFloor_FloorId(UUID hostelId, UUID floorId);
    List<Room> findByHostel_HostelIdAndFloor_FloorIdAndIsActive(UUID hostelId, UUID floorId,Boolean isActive);
    List<Room> findByHostel_HostelId(UUID hostelId);
    Boolean existsByRoomNumberAndFloor_FloorId(String roomNumber, UUID floorId);

    /**
     * Returns active rooms where room_type = 'PG_ROOM' OR room_type IS NULL (backward compat).
     */
    @Query("SELECT r FROM Room r WHERE r.hostel.hostelId = :hostelId AND r.floor.floorId = :floorId AND r.isActive = true AND (r.roomType = :roomType OR r.roomType IS NULL)")
    List<Room> findActiveRoomsByHostelAndFloorAndRoomTypeOrNull(
            @Param("hostelId") UUID hostelId,
            @Param("floorId") UUID floorId,
            @Param("roomType") RoomType roomType);

    /**
     * Returns active rooms where room_type = :roomType (exact match, no NULL fallback).
     */
    @Query("SELECT r FROM Room r WHERE r.hostel.hostelId = :hostelId AND r.floor.floorId = :floorId AND r.isActive = true AND r.roomType = :roomType")
    List<Room> findActiveRoomsByHostelAndFloorAndRoomType(
            @Param("hostelId") UUID hostelId,
            @Param("floorId") UUID floorId,
            @Param("roomType") RoomType roomType);

    /**
     * Enhanced Settlement System - Find rooms by hostel and active status for overbooking manager
     */
    List<Room> findByHostel_HostelIdAndIsActive(UUID hostelId, Boolean isActive);
    
    /**
     * Find rooms by hostel entity and active status
     */
    @Query("SELECT r FROM Room r WHERE r.hostel = :hostel AND r.isActive = :isActive")
    List<Room> findByHostelAndIsActive(@Param("hostel") com.krunity.HostelManagment.model.Hostel hostel, 
                                      @Param("isActive") Boolean isActive);

    @Query("""
            SELECT new com.krunity.HostelManagment.dto.RoomAvailabilityResponse(
                r.roomId,
                r.roomNumber,
                r.totalBeds,
                COUNT(ra)
            )
            FROM Room r
            LEFT JOIN RoomAllotment ra ON ra.room = r
                AND ra.startDate <= :endDate
                AND (ra.endDate IS NULL OR ra.endDate >= :startDate)
                AND ra.roomAllotmentStatus IN :occupyingStatuses
            WHERE r.floor.floorId = :floorId
                AND r.isActive = true
                AND (:roomType IS NULL OR r.roomType = :roomType OR (:roomType = com.krunity.HostelManagment.enums.RoomType.PG_ROOM AND r.roomType IS NULL))
            GROUP BY r.roomId, r.roomNumber, r.totalBeds
            HAVING r.totalBeds - COUNT(ra) > 0
            ORDER BY r.roomNumber
            """)
    List<RoomAvailabilityResponse> findAvailableRoomsByFloor(
            @Param("floorId") UUID floorId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("occupyingStatuses") Collection<RoomAllotmentStatus> occupyingStatuses,
            @Param("roomType") RoomType roomType);

    @Query("""
            SELECT COUNT(ra)
            FROM RoomAllotment ra
            WHERE ra.room.roomId = :roomId
                AND ra.startDate <= :endDate
                AND (ra.endDate IS NULL OR ra.endDate >= :startDate)
                AND ra.roomAllotmentStatus IN :occupyingStatuses
            """)
    long countOccupiedBeds(
            @Param("roomId") UUID roomId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("occupyingStatuses") Collection<RoomAllotmentStatus> occupyingStatuses);

    @Query("""
            SELECT COALESCE(SUM(r.totalBeds), 0)
            FROM Room r
            WHERE r.isActive = true
              AND r.hostel.owner.userId = :ownerId
              AND (:hostelId IS NULL OR r.hostel.hostelId = :hostelId)
            """)
    Long sumUsableBedsForOwnerDashboard(
            @Param("ownerId") UUID ownerId,
            @Param("hostelId") UUID hostelId);
}
