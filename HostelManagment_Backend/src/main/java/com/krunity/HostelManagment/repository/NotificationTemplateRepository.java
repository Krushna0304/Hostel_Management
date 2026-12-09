package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.enums.*;
import com.krunity.HostelManagment.model.NotificationTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationTemplateRepository extends JpaRepository<NotificationTemplate, UUID> {
    List<NotificationTemplate> findAllByOrderByNotificationTypeAscChannelAscVersionDesc();
    List<NotificationTemplate> findAll();
    Optional<NotificationTemplate> findFirstByNotificationTypeAndChannelAndApprovalStatusOrderByVersionDesc(
            String notificationType, NotificationChannel channel, NotificationTemplateApprovalStatus approvalStatus);
    Optional<NotificationTemplate> findFirstByTemplateKeyAndNotificationTypeAndChannelAndApprovalStatusOrderByVersionDesc(
            String templateKey, String notificationType, NotificationChannel channel,
            NotificationTemplateApprovalStatus approvalStatus);
    Optional<NotificationTemplate> findFirstByTemplateKeyAndChannelOrderByVersionDesc(
            String templateKey, NotificationChannel channel);
    boolean existsByTemplateKeyAndNotificationTypeAndChannel(
            String templateKey, String notificationType, NotificationChannel channel);
    Optional<NotificationTemplate> findFirstByProviderTemplateIdAndChannelOrderByVersionDesc(
            String providerTemplateId, NotificationChannel channel);
}
