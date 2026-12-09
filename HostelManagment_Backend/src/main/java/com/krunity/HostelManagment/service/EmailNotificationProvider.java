package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.enums.NotificationChannel;
import com.krunity.HostelManagment.model.NotificationTemplate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
public class EmailNotificationProvider implements NotificationProvider {
    private final JavaMailSender mailSender;

    public EmailNotificationProvider(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Override
    public boolean supports(NotificationChannel channel) {
        return channel == NotificationChannel.EMAIL;
    }

    @Override
    public ProviderSubmission send(NotificationChannel channel, NotificationTemplate template,
                                   String recipient, List<String> values) {
        if (recipient == null || recipient.isBlank()) {
            throw new IllegalArgumentException("Recipient email is required");
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(recipient);
        message.setSubject(template.getProviderTemplateId());
        message.setText(formatTemplate(template.getBody(), values));
        mailSender.send(message);
        return new ProviderSubmission("email:" + System.nanoTime());
    }

    private String formatTemplate(String body, List<String> values) {
        String result = body;
        int index = 0;
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("\\{([a-zA-Z][a-zA-Z0-9_]*)}")
                .matcher(result);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            String value = index < values.size() ? values.get(index++) : "";
            matcher.appendReplacement(buffer, java.util.regex.Matcher.quoteReplacement(value));
        }
        matcher.appendTail(buffer);
        return buffer.toString();
    }
}
