package com.krunity.HostelManagment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OwnerRegistrationResponse {

    private UUID userId;

    private String username;

    private String subscriptionStatus;

    private Boolean paymentRequired;

    private String orderId;

    private String razorpayKey;

    private String nextStep;
}
