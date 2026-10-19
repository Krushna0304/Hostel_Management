package com.krunity.HostelManagment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MfaDisableRequest {
    @NotBlank(message = "Password is required")
    private String password;
    private String totpCode;
    private String recoveryCode;
}
