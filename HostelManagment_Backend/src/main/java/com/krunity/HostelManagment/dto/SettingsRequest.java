package com.krunity.HostelManagment.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record SettingsRequest(boolean smsEnabled, boolean whatsappEnabled, boolean emailEnabled) {}


