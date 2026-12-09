package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.Mapper.RoomAllotmentMapper;
import com.krunity.HostelManagment.dto.RoomAllocationAvailabilityResponse;
import com.krunity.HostelManagment.dto.RoomAllocationDropdownResponse;
import com.krunity.HostelManagment.dto.RoomAllocationRequest;
import com.krunity.HostelManagment.dto.RoomAllocationResponse;
import com.krunity.HostelManagment.dto.RoomAllocationRoomResponse;
import com.krunity.HostelManagment.dto.RoomAllocationRoomsResponse;
import com.krunity.HostelManagment.service.RoomOverbookingManager;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;


//  REST Controller for Room Allocation API endpoints
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/rooms")
public class RoomAllocationController {

    private final RoomOverbookingManager roomOverbookingManager;

    @GetMapping("/{id}/availability")
    public ResponseEntity<RoomAllocationAvailabilityResponse> getRoomAvailability(
            @PathVariable("id") UUID roomId) {
        return ResponseEntity.ok(roomOverbookingManager.getRoomAvailabilityDisplay(roomId));
    }


//  Allocate room to tenant with overbooking support
    @PostMapping("/{id}/allocate")
    public ResponseEntity<RoomAllocationResponse> allocateRoom(
            @PathVariable("id") UUID roomId,
            @Valid @RequestBody RoomAllocationRequest allocationRequest) {

            RoomOverbookingManager.RoomAllocationResult result = 
                    roomOverbookingManager.allocateRoom(
                            roomId,
                            allocationRequest.getAgreementId(),
                            allocationRequest.getTenantId());
            RoomAllocationResponse response = RoomAllotmentMapper.toAllocationResponse(result);
            return result.isSuccessful()
                    ? ResponseEntity.ok(response)
                    : ResponseEntity.badRequest().body(response);
    }

//  Search for available rooms in hostel sorted by pending actions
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

//   Get simplified room list for dropdown with pending action counts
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

//  Get rooms sorted specifically by pending action count (already implemented in search endpoint)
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


}