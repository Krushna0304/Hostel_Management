package com.krunity.HostelManagment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Map;

public record TemplateTestRequest(@NotBlank @Size(max = 32) String recipientPhone,
                                  @NotNull Map<String, String> variables) {}