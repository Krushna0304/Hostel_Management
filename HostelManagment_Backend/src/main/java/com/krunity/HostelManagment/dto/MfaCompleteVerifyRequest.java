package com.krunity.HostelManagment.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MfaCompleteVerifyRequest {
    private String totpCode;
    private String recoveryCode;
}
