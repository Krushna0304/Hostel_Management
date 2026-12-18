package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.annotation.QuotaLimit;
import com.krunity.HostelManagment.Mapper.RoomAllotmentMapper;
import com.krunity.HostelManagment.dto.CreateRoomRequest;
import com.krunity.HostelManagment.dto.RoomAllocationRequest;
import com.krunity.HostelManagment.dto.RoomAllocationResponse;
import com.krunity.HostelManagment.dto.RoomAllotmentStatusResponse;
import com.krunity.HostelManagment.dto.RoomResponse;
import com.krunity.HostelManagment.dto.RoomTenantResponse;
import com.krunity.HostelManagment.service.AllotmentService;
import com.krunity.HostelManagment.service.RoomOverbookingManager;
import com.krunity.HostelManagment.service.RoomService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/hostels/{hostelId}/{floorId}/rooms")
public class RoomController {

    //CURD operations for Rooms
    private final RoomService roomService;
    private final AllotmentService allotmentService;
    private final RoomOverbookingManager roomOverbookingManager;

    @GetMapping
    public ResponseEntity<List<RoomResponse>> getAllRooms(@PathVariable String hostelId, @PathVariable String floorId) {
        List<RoomResponse> roomResponses = roomService.getAllRooms(hostelId,floorId,null,null);
        return ResponseEntity.ok(roomResponses);
    }

    @GetMapping("/filter")
    public ResponseEntity<List<RoomResponse>> getRoomsByFilter(
            @PathVariable String hostelId,
            @PathVariable String floorId,
            @RequestParam(required = false) LocalDate startDate,
            @RequestParam(required = false) LocalDate endDate,
            @RequestParam(name = "minAvailableBeds", required = false, defaultValue = "0") Long minBedCnt,
            @RequestParam(name = "roomType", required = false) String roomType,
            @RequestParam(name = "isActive", required = false) Boolean roomStatus)
    {
        List<RoomResponse> roomResponses = roomService.getRoomsByFilter(hostelId,floorId,startDate,endDate,minBedCnt,roomType,roomStatus);
        return ResponseEntity.ok(roomResponses);
    }


    @GetMapping("/active")
    public ResponseEntity<List<RoomResponse>> getAllActiveRooms(@PathVariable String hostelId,@PathVariable String floorId,
                                               @RequestParam(required = false) String roomType) {
        List<RoomResponse> roomResponses = roomService.getAllActiveRooms(hostelId, floorId, roomType);
        return ResponseEntity.ok(roomResponses);
    }

    //get Room details
    @GetMapping("/{roomId}")
    public ResponseEntity<RoomResponse> getRoomDetails(@PathVariable String hostelId,@PathVariable String roomId) {
            RoomResponse roomResponse = roomService.getRoom(hostelId,roomId);
            return ResponseEntity.ok(roomResponse);
    }

    @GetMapping("/{roomId}/tenants")
    @Transactional
    public ResponseEntity<List<RoomTenantResponse>> getTenantList(@PathVariable String hostelId,@PathVariable String roomId) {
            List<RoomTenantResponse> tenantResponses = roomService.getTenantList(hostelId, roomId);
            return ResponseEntity.ok(tenantResponses);
    }

//---------------------------------------------------------------------------------------------------------------
    //Add Room to Floor
    @QuotaLimit("ROOMS")
    @PostMapping
    public ResponseEntity<?> addRoomToFloor(@PathVariable String hostelId,@PathVariable String floorId
            ,@RequestBody @Valid CreateRoomRequest createRoomRequest) {

        roomService.createRoom(hostelId,floorId,createRoomRequest);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    //Update Room details
    @PutMapping("/{roomId}")
    public ResponseEntity<RoomResponse> updateRoomDetails(@PathVariable String hostelId,@PathVariable String roomId
            , @RequestBody @Valid CreateRoomRequest createRoomRequest) {
        RoomResponse roomResponse = roomService.updateRoom(hostelId,roomId,createRoomRequest);
        return ResponseEntity.ok(roomResponse);
    }

    //delete Room from Floor
    @DeleteMapping("/{roomId}")
    public ResponseEntity<?> deleteRoomFromFloor(@PathVariable String hostelId,@PathVariable String roomId) {
        roomService.deleteRoom(hostelId,roomId);
        return ResponseEntity.noContent().build();
    }


    @PostMapping("/{roomId}/allotments/{allotmentId}/activate")
    public ResponseEntity<RoomAllotmentStatusResponse> activateAllotment(
            @PathVariable UUID roomId,
            @PathVariable UUID allotmentId) {
        RoomAllotmentStatusResponse allotmentStatusResponse =
                allotmentService.markArrivalByOwner(roomId, allotmentId);
        return ResponseEntity.ok(allotmentStatusResponse);
    }

    // Allocate room to tenant with overbooking support
    @PostMapping("/{roomId}/allocate")
    public ResponseEntity<RoomAllocationResponse> allocateRoom(
            @PathVariable UUID roomId,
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
}
