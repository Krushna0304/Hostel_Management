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
public class RoomAllocationDropdownResponse {

    private UUID hostelId;
    private List<RoomOption> rooms;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RoomOption {
        private UUID roomId;
        private String roomNumber;
        private Integer totalBeds;
        private Integer available;
        private Integer pendingActions;
        private String status;
        private String displayText;
    }
}
