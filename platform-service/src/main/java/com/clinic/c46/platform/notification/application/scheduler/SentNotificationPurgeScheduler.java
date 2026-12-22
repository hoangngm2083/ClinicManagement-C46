package com.clinic.c46.platform.notification.application.scheduler;

import com.clinic.c46.platform.notification.application.port.out.SentNotificationRepository;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Drops dedupe rows nobody can match any more.
 *
 * <p>{@code NotificationDeduplicationGuard} refuses any event older than 24h outright, so a row past the
 * retention window below can never prevent a send - it would only grow the table for the lifetime of the
 * deployment. Kept well above 24h so a clock skew or a long DLQ pause cannot open a resend window.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SentNotificationPurgeScheduler {

    private final SentNotificationRepository sentNotifications;

    @Value("${notification.dedupe.retention-days:7}")
    private int retentionDays;

    @Scheduled(cron = "${notification.dedupe.purge-cron:0 30 3 * * *}")
    @Transactional
    public void purge() {
        Instant before = Instant.now().minus(Duration.ofDays(retentionDays));
        int removed = sentNotifications.deleteBySentAtBefore(before);
        if (removed > 0) {
            log.info("[SentNotificationPurgeScheduler] Removed {} dedupe rows older than {}", removed, before);
        }
    }
}
