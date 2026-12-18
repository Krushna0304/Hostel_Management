package com.krunity.HostelManagment.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krunity.HostelManagment.dto.RoomAllocationAvailabilityResponse;
import com.krunity.HostelManagment.dto.RoomAllocationRoomResponse;
import com.krunity.HostelManagment.service.AllotmentService;
import com.krunity.HostelManagment.service.RoomAvailabilityService;
import com.krunity.HostelManagment.service.RoomOverbookingManager;
import com.krunity.HostelManagment.service.RoomService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.*;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests room availability and allocation API endpoints.
 */
@ExtendWith(MockitoExtension.class)
class RoomAllocationControllerTest {

    @Mock
    private RoomOverbookingManager roomOverbookingManager;

    @InjectMocks
    private RoomAvailabilityController roomAvailabilityController;

    @Mock
    private RoomAvailabilityService roomAvailabilityService;

    @Mock
    private RoomService roomService;

    @Mock
    private AllotmentService allotmentService;

    @InjectMocks
    private RoomController roomController;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private UUID roomId;
    private UUID hostelId;
    private UUID floorId;
    private UUID tenantId;
    private String agreementId;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(roomAvailabilityController, roomController).build();
        objectMapper = new ObjectMapper();
        
        roomId = UUID.randomUUID();
        hostelId = UUID.randomUUID();
        floorId = UUID.randomUUID();
        tenantId = UUID.randomUUID();
        agreementId = "agreement_123";
        
    }

    @Test
    void testGetRoomAvailability_Success() throws Exception {
        // Arrange
        RoomAllocationAvailabilityResponse availabilityData = createMockAvailabilityData();
        when(roomOverbookingManager.getRoomAvailabilityDisplay(roomId))
                .thenReturn(availabilityData);

        // Act & Assert
        mockMvc.perform(get("/api/rooms/{id}/availability", roomId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.roomId").value(roomId.toString()))
                .andExpect(jsonPath("$.totalBedCapacity").value(10))
                .andExpect(jsonPath("$.upcomingDepartures").isArray());

        verify(roomOverbookingManager, times(1)).getRoomAvailabilityDisplay(roomId);
    }

    @Test
    void testGetRoomAvailability_RoomNotFound() throws Exception {
        // Arrange
        when(roomOverbookingManager.getRoomAvailabilityDisplay(roomId))
                .thenThrow(new IllegalArgumentException("Room not found"));

        // Act & Assert
        mockMvc.perform(get("/api/rooms/{id}/availability", roomId))
                .andExpect(status().isNotFound());

        verify(roomOverbookingManager, times(1)).getRoomAvailabilityDisplay(roomId);
    }

    @Test
    void testAllocateRoom_Success() throws Exception {
        // Arrange
        Map<String, Object> request = Map.of(
                "agreementId", agreementId,
                "tenantId", tenantId.toString()
        );

        RoomOverbookingManager.RoomAvailabilityInfo availabilityInfo = 
                createMockAvailabilityInfo();
        
        RoomOverbookingManager.RoomAllocationResult successResult = 
                RoomOverbookingManager.RoomAllocationResult.success(
                        "Room allocated successfully", 
                        5, 
                        availabilityInfo
                );

        when(roomOverbookingManager.allocateRoom(roomId, agreementId, tenantId))
                .thenReturn(successResult);

        // Act & Assert
        mockMvc.perform(post("/hostels/{hostelId}/{floorId}/rooms/{roomId}/allocate", hostelId, floorId, roomId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Room allocated successfully"))
                .andExpect(jsonPath("$.allocationOrder").value(5))
                .andExpect(jsonPath("$.overbookingDetected").value(false))
                .andExpect(jsonPath("$.availabilityInfo.roomId").value(roomId.toString()))
                .andExpect(jsonPath("$.availabilityInfo.activeAllotments").value(7));

        verify(roomOverbookingManager, times(1)).allocateRoom(roomId, agreementId, tenantId);
    }

    @Test
    void testAllocateRoom_AllocationFailed() throws Exception {
        // Arrange
        Map<String, Object> request = Map.of(
                "agreementId", agreementId,
                "tenantId", tenantId.toString()
        );

        RoomOverbookingManager.RoomAvailabilityInfo availabilityInfo = 
                createMockAvailabilityInfo();
        
        RoomOverbookingManager.RoomAllocationResult failureResult = 
                RoomOverbookingManager.RoomAllocationResult.failure(
                        "Room not available - capacity exceeded", 
                        true, 
                        availabilityInfo
                );

        when(roomOverbookingManager.allocateRoom(roomId, agreementId, tenantId))
                .thenReturn(failureResult);

        // Act & Assert
        mockMvc.perform(post("/hostels/{hostelId}/{floorId}/rooms/{roomId}/allocate", hostelId, floorId, roomId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Room not available - capacity exceeded"))
                .andExpect(jsonPath("$.overbookingDetected").value(true));

        verify(roomOverbookingManager, times(1)).allocateRoom(roomId, agreementId, tenantId);
    }

    @Test
    void testAllocateRoom_MissingParameters() throws Exception {
        // Arrange
        Map<String, Object> request = Map.of("agreementId", agreementId);
        // Missing tenantId

        // Act & Assert
        mockMvc.perform(post("/hostels/{hostelId}/{floorId}/rooms/{roomId}/allocate", hostelId, floorId, roomId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());

        verify(roomOverbookingManager, never()).allocateRoom(any(), any(), any());
    }

    @Test
    void testSearchAvailableRooms_Success() throws Exception {
        // Arrange
        List<RoomAllocationRoomResponse> roomsList = createMockRoomsList();
        when(roomOverbookingManager.getRoomsSortedByPendingActions(hostelId))
                .thenReturn(roomsList);

        // Act & Assert
        mockMvc.perform(get("/api/rooms/search/available")
                        .param("hostelId", hostelId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hostelId").value(hostelId.toString()))
                .andExpect(jsonPath("$.rooms").isArray())
                .andExpect(jsonPath("$.rooms").isNotEmpty())
                .andExpect(jsonPath("$.rooms[0].tenantActionPendingCount").exists())
                .andExpect(jsonPath("$.totalRooms").value(roomsList.size()));

        verify(roomOverbookingManager, times(1)).getRoomsSortedByPendingActions(hostelId);
    }

    @Test
    void testGetRoomDropdownData_Success() throws Exception {
        // Arrange
        List<RoomAllocationRoomResponse> roomsList = createMockRoomsList();
        when(roomOverbookingManager.getRoomsSortedByPendingActions(hostelId))
                .thenReturn(roomsList);

        // Act & Assert
        mockMvc.perform(get("/api/rooms/dropdown")
                        .param("hostelId", hostelId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hostelId").value(hostelId.toString()))
                .andExpect(jsonPath("$.rooms").isArray())
                .andExpect(jsonPath("$.rooms[0].roomId").exists())
                .andExpect(jsonPath("$.rooms[0].roomNumber").exists())
                .andExpect(jsonPath("$.rooms[0].totalBeds").exists())
                .andExpect(jsonPath("$.rooms[0].available").exists())
                .andExpect(jsonPath("$.rooms[0].displayText").exists());

        verify(roomOverbookingManager, times(1)).getRoomsSortedByPendingActions(hostelId);
    }

    @Test
    void testGetRoomsSortedByPendingActions_Success() throws Exception {
        // Arrange
        List<RoomAllocationRoomResponse> sortedRooms = createMockRoomsList();
        when(roomOverbookingManager.getRoomsSortedByPendingActions(hostelId))
                .thenReturn(sortedRooms);

        // Act & Assert
        mockMvc.perform(get("/api/rooms/sorted/by-pending-actions")
                        .param("hostelId", hostelId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hostelId").value(hostelId.toString()))
                .andExpect(jsonPath("$.rooms").isArray())
                .andExpect(jsonPath("$.sortedBy").value("tenantActionPendingCount"))
                .andExpect(jsonPath("$.sortOrder").value("ascending"));

        verify(roomOverbookingManager, times(1)).getRoomsSortedByPendingActions(hostelId);
    }

    @Test
    void testSearchAvailableRooms_InternalServerError() throws Exception {
        // Arrange
        when(roomOverbookingManager.getRoomsSortedByPendingActions(hostelId))
                .thenThrow(new RuntimeException("Database error"));

        // Act & Assert
        mockMvc.perform(get("/api/rooms/search/available")
                        .param("hostelId", hostelId.toString()))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.containsString("Failed to search available rooms")));

        verify(roomOverbookingManager, times(1)).getRoomsSortedByPendingActions(hostelId);
    }

    // Helper methods

    private RoomAllocationAvailabilityResponse createMockAvailabilityData() {
        return RoomAllocationAvailabilityResponse.builder()
                .roomId(roomId)
                .roomNumber("A-101")
                .totalBedCapacity(10)
                .currentOccupancy(7)
                .tenantActionPendingCount(2)
                .actualAvailableBeds(3)
                .overbookingDetected(false)
                .allocationStatus("AVAILABLE")
                .upcomingDepartures(new ArrayList<>())
                .build();
    }

    private RoomOverbookingManager.RoomAvailabilityInfo createMockAvailabilityInfo() {
        return new RoomOverbookingManager.RoomAvailabilityInfo(
                roomId,
                "A-101",
                10,
                7,
                2,
                3,
                false,
                "AVAILABLE"
        );
    }

    private List<RoomAllocationRoomResponse> createMockRoomsList() {
        return List.of(
                RoomAllocationRoomResponse.builder()
                        .roomId(UUID.randomUUID())
                        .roomNumber("A-101")
                        .totalBedCapacity(10)
                        .currentOccupancy(7)
                        .tenantActionPendingCount(1)
                        .actualAvailableBeds(3)
                        .overbookingDetected(false)
                        .allocationStatus("AVAILABLE")
                        .build(),
                RoomAllocationRoomResponse.builder()
                        .roomId(UUID.randomUUID())
                        .roomNumber("A-102")
                        .totalBedCapacity(8)
                        .currentOccupancy(6)
                        .tenantActionPendingCount(2)
                        .actualAvailableBeds(2)
                        .overbookingDetected(false)
                        .allocationStatus("AVAILABLE_PENDING_LIMITED")
                        .build()
        );
    }
}
