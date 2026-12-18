package com.krunity.HostelManagment.dto;

import jakarta.validation.constraints.NotBlank;

public  record UpdateSettingRequest(@NotBlank String method, boolean isAllowed) {
}
