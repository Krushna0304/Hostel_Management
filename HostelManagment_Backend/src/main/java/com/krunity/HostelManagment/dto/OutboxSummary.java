package com.krunity.HostelManagment.dto;

public record OutboxSummary(long pending, long processing, long submitted, long delivered, long failed) {}

