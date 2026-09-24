package com.clinic.c46.platform.notification.application.service.notification;

import com.clinic.c46.platform.notification.application.port.out.SentNotificationRepository;
import com.clinic.c46.platform.notification.infrastructure.adapter.persistence.jpa.projection.SentNotification;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The second and third layers of defence against resending old notifications on replay
 * (docs/refactor/03-step3-cross-bc-commands.md#3.3): a redelivered event is a no-op if it already has a row
 * here, and an event older than {@link #MAX_EVENT_AGE} is never sent regardless. The first layer - pinning the
 * "platform-notification" processing group's initial token to head - is what keeps a brand new policy from
 * replaying the whole event history on its first deploy; this guard covers what that cannot: genuine
 * redelivery of a recent event after a crash or DLQ retry.
 *
 * <p>The check, the send and the record must run in one transaction: sending outside it risks a crash between
 * a successful send and the row being written, which would resend on retry.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationDeduplicationGuard {

    private static final Duration MAX_EVENT_AGE = Duration.ofHours(24);

    private final SentNotificationRepository sentNotifications;

    @Transactional
    public void sendOnce(String eventId, String channel, Instant eventTimestamp, Runnable send) {
        if (eventTimestamp.isBefore(Instant.now().minus(MAX_EVENT_AGE))) {
            log.warn("[NotificationDeduplicationGuard] Skipping {} for event {}: older than 24h ({})",
                    channel, eventId, eventTimestamp);
            return;
        }
        if (sentNotifications.existsById(eventId)) {
            log.info("[NotificationDeduplicationGuard] {} for event {} already sent, ignoring redelivery",
                    channel, eventId);
            return;
        }

        send.run();
        sentNotifications.save(new SentNotification(eventId, channel, Instant.now()));
    }
}
