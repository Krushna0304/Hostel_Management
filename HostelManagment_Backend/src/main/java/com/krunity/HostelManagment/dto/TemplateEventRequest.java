package com.krunity.HostelManagment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TemplateEventRequest(@NotBlank @Size(max = 100) String notificationType) {}