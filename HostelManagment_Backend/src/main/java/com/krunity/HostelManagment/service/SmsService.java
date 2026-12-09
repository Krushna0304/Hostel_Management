package com.krunity.HostelManagment.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
public class SmsService {
    private final NotificationManagementService notificationManagementService;

    public SmsService(NotificationManagementService notificationManagementService) {
        this.notificationManagementService = notificationManagementService;
    }
    
    public void sendSms(String toPhoneNumber, String messageBody) {
        notificationManagementService.enqueueLegacySms(toPhoneNumber, messageBody,
                "legacy-sms:" + UUID.randomUUID());
    }
    
    public void sendOtp(String toPhoneNumber, String otp) {
        String message = String.format(
            "Your cash payment verification OTP is: %s\n\n" +
            "This OTP is valid for 10 minutes.\n\n" +
            "Do not share this OTP with anyone.\n\n" +
            "- Hostel Management System",
            otp
        );
        
        sendSms(toPhoneNumber, message);
    }
    
    /**
     * Send custom message (for reminders, notifications, etc.)
     */
    public void sendMessage(String toPhoneNumber, String messageBody) {
        sendSms(toPhoneNumber, messageBody);
    }
}
