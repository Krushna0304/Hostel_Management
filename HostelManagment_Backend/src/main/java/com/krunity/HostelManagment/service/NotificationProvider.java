package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.enums.NotificationChannel;
import com.krunity.HostelManagment.model.NotificationTemplate;

import java.util.List;

public interface NotificationProvider {
    boolean supports(NotificationChannel channel);

    ProviderSubmission send(NotificationChannel channel, NotificationTemplate template,
                            String recipient, List<String> values);
}
