package com.krunity.HostelManagment.dto;

import com.krunity.HostelManagment.enums.NotificationChannel;
import com.krunity.HostelManagment.enums.NotificationDeliveryMode;
import jakarta.validation.constraints.*;

public record PolicyRequest(@NotBlank @Size(max = 100) String notificationType, @NotNull NotificationChannel channel, boolean enabled,
                            @Size(max = 100) String templateKey,
                            @NotNull NotificationDeliveryMode deliveryMode, @Min(1) @Max(99) int priority, @Min(1) @Max(10) int maxAttempts) {}
