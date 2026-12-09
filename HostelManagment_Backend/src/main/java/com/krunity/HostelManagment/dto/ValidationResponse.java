package com.krunity.HostelManagment.dto;

import lombok.Data;

@Data
public class ValidationResponse {
    private boolean valid;
    public ValidationResponse(boolean valid) { this.valid = valid; }
}