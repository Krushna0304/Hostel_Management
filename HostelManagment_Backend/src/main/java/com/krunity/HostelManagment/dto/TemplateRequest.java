package com.krunity.HostelManagment.dto;

import com.krunity.HostelManagment.enums.NotificationChannel;
import com.krunity.HostelManagment.enums.NotificationTemplateApprovalStatus;
import com.krunity.HostelManagment.enums.NotificationVariableType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TemplateRequest(@Size(max = 100) String templateKey, @NotBlank @Size(max = 100) String notificationType,
                              @NotNull NotificationChannel channel, NotificationVariableType variableType,
                              @NotBlank @Size(max = 16) String locale, @Min(1) int version,
                              @NotNull NotificationTemplateApprovalStatus approvalStatus, @NotBlank String body,
                              @Size(max = 150) String providerTemplateId, @Size(max = 64) String dltEntityId,
                              @Size(max = 64) String dltHeaderId, @Size(max = 32) String providerCategory,
                              @Size(max = 200) String footerText,
                              @Size(max = 200) String headerText, @Size(max = 500) String headerExample,
                              String bodyExamplesJson, String buttonsJson) {}
