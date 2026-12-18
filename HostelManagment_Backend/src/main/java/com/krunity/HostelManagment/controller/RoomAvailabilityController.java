package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.RoomAvailabilityResponse;
import com.krunity.HostelManagment.dto.RoomAllocationAvailabilityResponse;
import com.krunity.HostelManagment.dto.RoomAllocationDropdownResponse;
import com.krunity.HostelManagment.dto.RoomAllocationRoomResponse;
import com.krunity.HostelManagment.dto.RoomAllocationRoomsResponse;
import com.krunity.HostelManagment.enums.RoomType;
import com.krunity.HostelManagment.service.RoomAvailabilityService;
import com.krunity.HostelManagment.service.RoomOverbookingManager;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/rooms")
public class RoomAvailabilityController {

    private final RoomAvailabilityService roomAvailabilityService;
    private final RoomOverbookingManager roomOverbookingManager;

    @GetMapping("/{id}/availability")
    public ResponseEntity<RoomAllocationAvailabilityResponse> getRoomAvailability(
            @PathVariable("id") UUID roomId) {
        return ResponseEntity.ok(roomOverbookingManager.getRoomAvailabilityDisplay(roomId));
    }

    // Search for available rooms in hostel sorted by pending actions
    @GetMapping("/search/available")
    public ResponseEntity<RoomAllocationRoomsResponse> searchAvailableRooms(@RequestParam UUID hostelId) {
        List<RoomAllocationRoomResponse> availableRooms =
                roomOverbookingManager.getRoomsSortedByPendingActions(hostelId);

        return ResponseEntity.ok(RoomAllocationRoomsResponse.builder()
                .hostelId(hostelId)
                .rooms(availableRooms)
                .totalRooms(availableRooms.size())
                .build());
    }

    // Get simplified room list for dropdown with pending action counts
    @GetMapping("/dropdown")
    public ResponseEntity<RoomAllocationDropdownResponse> getRoomDropdownData(@RequestParam UUID hostelId) {
        List<RoomAllocationRoomResponse> rooms =
                roomOverbookingManager.getRoomsSortedByPendingActions(hostelId);

        List<RoomAllocationDropdownResponse.RoomOption> dropdownData = rooms.stream()
                .map(room -> RoomAllocationDropdownResponse.RoomOption.builder()
                        .roomId(room.getRoomId())
                        .roomNumber(room.getRoomNumber())
                        .totalBeds(room.getTotalBedCapacity())
                        .available(room.getActualAvailableBeds())
                        .pendingActions(room.getTenantActionPendingCount())
                        .status(room.getAllocationStatus())
                        .displayText(room.getRoomNumber() + " (" +
                                room.getActualAvailableBeds() + "/" +
                                room.getTotalBedCapacity() + " beds, " +
                                room.getTenantActionPendingCount() + " pending)")
                        .build())
                .toList();

        return ResponseEntity.ok(RoomAllocationDropdownResponse.builder()
                .hostelId(hostelId)
                .rooms(dropdownData)
                .build());
    }

    // Get rooms sorted by pending action count
    @GetMapping("/sorted/by-pending-actions")
    public ResponseEntity<RoomAllocationRoomsResponse> getRoomsSortedByPendingActions(@RequestParam UUID hostelId) {
        List<RoomAllocationRoomResponse> sortedRooms =
                roomOverbookingManager.getRoomsSortedByPendingActions(hostelId);

        return ResponseEntity.ok(RoomAllocationRoomsResponse.builder()
                .hostelId(hostelId)
                .rooms(sortedRooms)
                .sortedBy("tenantActionPendingCount")
                .sortOrder("ascending")
                .build());
    }

    @GetMapping("/available")
    public ResponseEntity<List<RoomAvailabilityResponse>> getAvailableRooms(
            @RequestParam UUID floorId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) String roomType) {

        RoomType parsedRoomType = parseRoomType(roomType);

        List<RoomAvailabilityResponse> rooms = roomAvailabilityService.getAvailableRooms(floorId, startDate, endDate , parsedRoomType);
        return ResponseEntity.ok(rooms);
    }

    private RoomType parseRoomType(String roomType) {

        if (roomType == null || roomType.isBlank()) {
            return null;
        }

        try {
            return RoomType.valueOf(
                    roomType.trim().toUpperCase(Locale.ROOT)
            );
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(
                    "Invalid roomType. Allowed values: PG_ROOM, FLAT."
            );
        }
    }
}
