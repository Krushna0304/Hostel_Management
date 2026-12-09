package com.krunity.HostelManagment.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateFloorRequest {
        @NotNull(message = "Floor number is required")
        private Integer floorNumber;
}
