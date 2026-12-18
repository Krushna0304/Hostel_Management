package com.krunity.HostelManagment.model;

import java.util.UUID;

public record CashPaymentOtpCandidate(UUID paymentOtpId, String otpHash) {
}
