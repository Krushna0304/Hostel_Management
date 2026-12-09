package com.krunity.HostelManagment.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class RoomAllotmentStatusResponse {

    public String allotmentId;
    public String status;
    public boolean tenantMarkedLeft;
    public boolean ownerMarkedLeft;
}
