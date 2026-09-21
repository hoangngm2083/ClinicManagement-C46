package com.clinic.c46.platform.notification.application.service.notification;

import com.clinic.c46.platform.notification.domain.event.NotificationEvent;
import com.clinic.c46.platform.notification.domain.valueObject.NotificationChannel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Service chung để gửi thông báo qua nhiều kênh
 * Sử dụng Strategy Pattern thay vì Observer Pattern
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationSenderService {

    private final NotificationStrategyRegistry notificationStrategyRegistry;

    public void sendEmail(String userId, String recipient, String subject, String content) {
        NotificationEvent event = NotificationEvent.builder()
                .userId(userId)
                .message("Email notification")
                .channel(NotificationChannel.EMAIL)
                .recipient(recipient)
                .subject(subject)
                .content(content)
                .timestamp(LocalDateTime.now())
                .build();

        notificationStrategyRegistry.sendNotification(event);
    }

    public void sendSMS(String userId, String phoneNumber, String message) {
        NotificationEvent event = NotificationEvent.builder()
                .userId(userId)
                .message(message)
                .channel(NotificationChannel.SMS)
                .recipient(phoneNumber)
                .content(message)
                .timestamp(LocalDateTime.now())
                .build();

        notificationStrategyRegistry.sendNotification(event);
    }

    public void sendZaloMessage(String userId, String zaloId, String message) {
        NotificationEvent event = NotificationEvent.builder()
                .userId(userId)
                .message(message)
                .channel(NotificationChannel.ZALO)
                .recipient(zaloId)
                .content(message)
                .timestamp(LocalDateTime.now())
                .build();

        notificationStrategyRegistry.sendNotification(event);
    }

    /**
     * Gửi thông báo tùy chỉnh qua bất kỳ kênh nào
     */
    public void sendNotification(NotificationEvent event) {
        notificationStrategyRegistry.sendNotification(event);
    }
}
