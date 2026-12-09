package com.krunity.HostelManagment.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ProviderDeliveryCallback(
        @JsonAlias({"request_id", "requestId", "message_uuid", "uuid"}) String providerReference,
        String status,
        @JsonAlias({"failure_reason", "failureReason", "reason"}) String failureReason) { }