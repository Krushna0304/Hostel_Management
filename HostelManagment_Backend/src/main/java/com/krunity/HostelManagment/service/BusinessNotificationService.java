package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.model.Agreement;
import com.krunity.HostelManagment.model.User;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;

import java.math.BigDecimal;
import java.util.Map;
import com.krunity.HostelManagment.enums.NotificationChannel;

/** Business-event adapter: creates no provider requests and owns no message text. */
@Service
public class BusinessNotificationService {
    private final NotificationManagementService notifications;
    @Value("${app.frontend.url:https://hostel-management-dashboard.onrender.com}")
    private String frontendUrl;
    public BusinessNotificationService(NotificationManagementService notifications) { this.notifications = notifications; }

    public void agreementCreated(Agreement agreement, User tenant, String hostelName, String roomNumber) {
        if (tenant.getPhoneNumber() == null || tenant.getPhoneNumber().isBlank()) return;
        notifications.enqueueEnabledChannels(NotificationManagementService.AGREEMENT_CREATED, tenant.getPhoneNumber(), Map.of(
                "tenantName", safe(tenant.getDisplayName()),
                "hostelRoom", safe(hostelName) + " - Room " + safe(roomNumber),
                "activationUrl", frontendUrl + "/tenant/activate?token=" + agreement.getQrToken()
        ), "agreement-created:" + agreement.getId() + ":" + tenant.getUserId());
        if (tenant.getUsername() != null && tenant.getUsername().contains("@")) {
            try {
                notifications.enqueue(
                        NotificationManagementService.AGREEMENT_CREATED,
                        NotificationChannel.EMAIL,
                        tenant.getUsername(),
                        Map.of(
                                "tenantName", safe(tenant.getDisplayName()),
                                "hostelRoom", safe(hostelName) + " - Room " + safe(roomNumber),
                                "activationUrl", frontendUrl + "/tenant/activate?token=" + agreement.getQrToken()),
                        "agreement-created:" + agreement.getId() + ":" + tenant.getUserId() + ":EMAIL");
            } catch (IllegalStateException exception) {
                org.slf4j.LoggerFactory.getLogger(getClass())
                        .warn("Agreement email notification skipped: {}", exception.getMessage());
            }
        }
    }

    public void otherChargeCreated(String chargeId, User tenant, String chargeName, BigDecimal amount) {
        if (tenant.getPhoneNumber() == null || tenant.getPhoneNumber().isBlank()) return;
        notifications.enqueueEnabledChannels(NotificationManagementService.OTHER_CHARGE_CREATED, tenant.getPhoneNumber(), Map.of(
                "tenantName", safe(tenant.getDisplayName()), "chargeName", safe(chargeName),
                "amount", amount == null ? "0.00" : amount.toPlainString()
        ), "other-charge-created:" + chargeId + ":" + tenant.getUserId());
    }
    private String safe(String value) { return value == null ? "N/A" : value; }


    public void sendAgreementActivatedSmsToTenant(Agreement agreement, User tenant, String hostelName, String roomNumber) {
        if (tenant.getPhoneNumber() == null || tenant.getPhoneNumber().isBlank()) return;
        notifications.enqueueEnabledChannels(NotificationManagementService.AGREEMENT_CREATED, tenant.getPhoneNumber(), Map.of(
                "tenantName", safe(tenant.getDisplayName()),
                "hostelRoom", safe(hostelName) + " - Room " + safe(roomNumber),
                "activationUrl", frontendUrl + "/tenant/activate?token=" + agreement.getQrToken()
        ), "agreement-created:" + agreement.getId() + ":" + tenant.getUserId());
        if (tenant.getUsername() != null && tenant.getUsername().contains("@")) {
            try {
                notifications.enqueue(
                        NotificationManagementService.AGREEMENT_CREATED,
                        NotificationChannel.EMAIL,
                        tenant.getUsername(),
                        Map.of(
                                "tenantName", safe(tenant.getDisplayName()),
                                "hostelRoom", safe(hostelName) + " - Room " + safe(roomNumber),
                                "activationUrl", frontendUrl + "/tenant/activate?token=" + agreement.getQrToken()),
                        "agreement-created:" + agreement.getId() + ":" + tenant.getUserId() + ":EMAIL");
            } catch (IllegalStateException exception) {
                org.slf4j.LoggerFactory.getLogger(getClass())
                        .warn("Agreement email notification skipped: {}", exception.getMessage());
            }
        }
    }

    public void sendAgreementAcceptedNotification(Agreement agreement, User tenant, String hostelName, String roomNumber) {
        if (tenant.getPhoneNumber() == null || tenant.getPhoneNumber().isBlank()) return;
        notifications.enqueueEnabledChannels(NotificationManagementService.AGREEMENT_CREATED, tenant.getPhoneNumber(), Map.of(
                "tenantName", safe(tenant.getDisplayName()),
                "hostelRoom", safe(hostelName) + " - Room " + safe(roomNumber),
                "activationUrl", frontendUrl + "/tenant/activate?token=" + agreement.getQrToken()
        ), "agreement-created:" + agreement.getId() + ":" + tenant.getUserId());
        if (tenant.getUsername() != null && tenant.getUsername().contains("@")) {
            try {
                notifications.enqueue(
                        NotificationManagementService.AGREEMENT_CREATED,
                        NotificationChannel.EMAIL,
                        tenant.getUsername(),
                        Map.of(
                                "tenantName", safe(tenant.getDisplayName()),
                                "hostelRoom", safe(hostelName) + " - Room " + safe(roomNumber),
                                "activationUrl", frontendUrl + "/tenant/activate?token=" + agreement.getQrToken()),
                        "agreement-created:" + agreement.getId() + ":" + tenant.getUserId() + ":EMAIL");
            } catch (IllegalStateException exception) {
                org.slf4j.LoggerFactory.getLogger(getClass())
                        .warn("Agreement email notification skipped: {}", exception.getMessage());
            }
        }
    }


}
