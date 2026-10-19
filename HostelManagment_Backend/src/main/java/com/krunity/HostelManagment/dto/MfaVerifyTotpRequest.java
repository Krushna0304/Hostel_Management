package com.krunity.HostelManagment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MfaVerifyTotpRequest {
    @NotBlank(message = "TOTP code is required")
    private String totpCode;
}
