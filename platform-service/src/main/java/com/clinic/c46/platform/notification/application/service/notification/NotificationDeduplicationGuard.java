package com.clinic.c46.platform.notification.application.service.notification;

import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * The second and third layers of defence against resending old notifications on replay
 * (docs/refactor/03-step3-cross-bc-commands.md#3.3): a redelivered event is a no-op if it already has a row in
 * {@link SentNotificationLedger}, and an event older than {@link #MAX_EVENT_AGE} is never sent regardless. The
 * first layer - pinning the "platform-notification" processing group's initial token to head - is what keeps a
 * brand new policy from replaying the whole event history on its first deploy; this guard covers what that
 * cannot: genuine redelivery of a recent event after a crash or DLQ retry.
 *
 * <p>Nothing thrown by {@code send} may leave this method. The caller is an event handler inside the processor's
 * transaction, and one permanently broken email - a template that cannot render, an address the server rejects -
 * would otherwise fail that transaction on every retry and stop every later notification with it. The record is
 * written before the send for the same reason: an email that cannot be sent is not retried forever.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationDeduplicationGuard {

    private static final Duration MAX_EVENT_AGE = Duration.ofHours(24);

    private final SentNotificationLedger ledger;

    public void sendOnce(String eventId, String channel, Instant eventTimestamp, Runnable send) {
        if (eventTimestamp.isBefore(Instant.now().minus(MAX_EVENT_AGE))) {
            log.warn("[NotificationDeduplicationGuard] Skipping {} for event {}: older than 24h ({})",
                    channel, eventId, eventTimestamp);
            return;
        }

        try {
            if (!ledger.claim(eventId, channel)) {
                log.info("[NotificationDeduplicationGuard] {} for event {} already sent, ignoring redelivery",
                        channel, eventId);
                return;
            }
        } catch (DataIntegrityViolationException e) {
            log.info("[NotificationDeduplicationGuard] {} for event {} claimed concurrently, ignoring",
                    channel, eventId);
            return;
        }

        try {
            send.run();
        } catch (RuntimeException e) {
            log.error("[NotificationDeduplicationGuard] {} for event {} failed and will not be retried",
                    channel, eventId, e);
        }
    }
}
