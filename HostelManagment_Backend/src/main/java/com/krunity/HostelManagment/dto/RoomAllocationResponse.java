package com.krunity.HostelManagment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RoomAllocationResponse {

    private Boolean success;
    private String message;
    private Integer allocationOrder;
    private Boolean overbookingDetected;
    private AvailabilityInfo availabilityInfo;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AvailabilityInfo {
        private UUID roomId;
        private String roomNumber;
        private Integer totalBedCapacity;
        private Integer activeAllotments;
        private Integer pendingActionCount;
        private Integer actualAvailableBeds;
        private Boolean overbookingScenario;
        private String allocationStatus;
    }
}
