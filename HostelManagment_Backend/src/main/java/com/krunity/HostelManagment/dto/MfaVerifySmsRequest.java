package com.krunity.HostelManagment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MfaVerifySmsRequest {
    @NotBlank(message = "OTP code is required")
    private String otpCode;
}
