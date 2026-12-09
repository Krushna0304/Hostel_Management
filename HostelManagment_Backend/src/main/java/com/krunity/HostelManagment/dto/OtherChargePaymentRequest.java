package com.krunity.HostelManagment.dto;

import com.krunity.HostelManagment.enums.PaymentMode;

import java.math.BigDecimal;

public record OtherChargePaymentRequest(
        BigDecimal amount,
        PaymentMode paymentMode, // "ONLINE" or "CASH"
        String otp, // Required for cash payments
        String razorpayOrderId, // For online payments
        String razorpayPaymentId, // For online payments
        String razorpaySignature) {
}
