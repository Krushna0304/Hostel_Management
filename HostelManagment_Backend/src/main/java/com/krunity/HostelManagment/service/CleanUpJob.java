package com.krunity.HostelManagment.service;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CleanUpJob {
    private final CashPaymentOtpService cleanupService;

    @Scheduled(cron = "${app.cash-payment-otp.cleanup-cron}")
    public void cleanupExpiredOtps() {
        cleanupService.cleanupExpiredOtps();
    }
}
