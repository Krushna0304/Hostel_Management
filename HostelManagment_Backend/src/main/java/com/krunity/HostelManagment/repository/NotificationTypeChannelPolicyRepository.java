package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.enums.NotificationChannel;
import com.krunity.HostelManagment.model.NotificationTypeChannelPolicy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationTypeChannelPolicyRepository extends JpaRepository<NotificationTypeChannelPolicy, UUID> {
    Optional<NotificationTypeChannelPolicy> findByNotificationTypeAndChannel(String notificationType, NotificationChannel channel);
    List<NotificationTypeChannelPolicy> findByNotificationType(String notificationType);
    List<NotificationTypeChannelPolicy> findByNotificationTypeOrderByPriorityAsc(String notificationType);
}
