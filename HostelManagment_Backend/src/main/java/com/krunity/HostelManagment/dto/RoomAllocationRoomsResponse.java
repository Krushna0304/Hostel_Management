package com.krunity.HostelManagment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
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
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RoomAllocationRoomsResponse {

    private UUID hostelId;
    private List<RoomAllocationRoomResponse> rooms;
    private Integer totalRooms;
    private String sortedBy;
    private String sortOrder;
}
