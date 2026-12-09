package com.krunity.HostelManagment.dto;


import lombok.Data;

@Data
public class VerificationResponse {
    public boolean valid;

    public VerificationResponse(boolean valid) {
        this.valid = valid;
    }
}
