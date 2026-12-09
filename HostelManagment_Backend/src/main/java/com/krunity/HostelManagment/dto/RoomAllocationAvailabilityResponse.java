package com.krunity.HostelManagment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoomAllocationAvailabilityResponse {

    private UUID roomId;
    private String roomNumber;
    private Integer totalBedCapacity;
    private Integer currentOccupancy;
    private Integer tenantActionPendingCount;
    private Integer actualAvailableBeds;
    private Boolean overbookingDetected;
    private String allocationStatus;
    private List<RoomAvailabilityDto.UpcomingDeparture> upcomingDepartures;
}
