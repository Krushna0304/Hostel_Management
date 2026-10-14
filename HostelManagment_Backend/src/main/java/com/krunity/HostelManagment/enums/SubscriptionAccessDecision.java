package com.krunity.HostelManagment.enums;

public record SubscriptionAccessDecision(
        boolean allowed,
        SubscriptionAccessResult result,
        String message
) {}