package com.krunity.HostelManagment.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ProviderTemplateCallback(
        @JsonAlias({"template_name", "templateName", "name"}) String templateName,
        @JsonAlias({"template_status", "templateStatus", "status"}) String status,
        @JsonAlias({"reason", "failureReason", "rejection_reason"}) String reason) { }
