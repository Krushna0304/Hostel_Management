package com.krunity.HostelManagment.Mapper;


import com.krunity.HostelManagment.dto.RoomAllocationResponse;
import com.krunity.HostelManagment.dto.RoomTenantResponse;
import com.krunity.HostelManagment.model.RoomAllotment;
import com.krunity.HostelManagment.service.RoomOverbookingManager;

public class RoomAllotmentMapper {

    public static RoomTenantResponse mapToRoomTenantResponse(RoomAllotment roomAllotment){
        return RoomTenantResponse.builder()
                .roomId(roomAllotment.getRoom().getRoomId().toString())
                .allotmentId(roomAllotment.getAllotmentId().toString())
                .tenantId(roomAllotment.getTenant().getUserId().toString())
                .tenantName(roomAllotment.getTenant().getDisplayName())
                .phoneNumber(roomAllotment.getTenant().getPhoneNumber())
                .planName(null) // Plan info not directly available in RoomAllotment
                .allotmentDate(roomAllotment.getStartDate() != null
                        ? java.sql.Date.valueOf(roomAllotment.getStartDate())
                        : null)
                .agreementEndDate(roomAllotment.getEndDate()) // End date from room_allotments table
                .roomAllotmentStatus(roomAllotment.getRoomAllotmentStatus().name())
                .coTenantNames(null) // PG rooms don't have co-tenants
                .agreementType("ROOM") // This will be overridden in the service
                .build();
    }

    public static RoomAllocationResponse toAllocationResponse(RoomOverbookingManager.RoomAllocationResult result) {
        RoomOverbookingManager.RoomAvailabilityInfo availability = result.getAvailabilityInfo();
        RoomAllocationResponse.AvailabilityInfo availabilityInfo = availability == null
                ? null
                : RoomAllocationResponse.AvailabilityInfo.builder()
                .roomId(availability.getRoomId())
                .roomNumber(availability.getRoomNumber())
                .totalBedCapacity(availability.getTotalBedCapacity())
                .activeAllotments(availability.getActiveAllotments())
                .pendingActionCount(availability.getPendingActionCount())
                .actualAvailableBeds(availability.getActualAvailableBeds())
                .overbookingScenario(availability.isOverbookingScenario())
                .allocationStatus(availability.getAllocationStatus())
                .build();

        return RoomAllocationResponse.builder()
                .success(result.isSuccessful())
                .message(result.getMessage())
                .allocationOrder(result.getAllocationOrder())
                .overbookingDetected(result.isOverbookingDetected())
                .availabilityInfo(availabilityInfo)
                .build();
    }
}
