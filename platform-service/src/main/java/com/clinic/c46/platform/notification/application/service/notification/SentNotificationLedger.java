package com.clinic.c46.platform.notification.application.service.notification;

import com.clinic.c46.platform.notification.application.port.out.SentNotificationRepository;
import com.clinic.c46.platform.notification.infrastructure.adapter.persistence.jpa.projection.SentNotification;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records that one notification was sent, in its own transaction.
 *
 * <p>Separate bean and {@code REQUIRES_NEW} on purpose. The event processor runs each batch in a transaction; if
 * the claim were part of it, a duplicate-key violation - or any later failure - would mark that transaction
 * rollback-only and the whole batch would fail at commit, over and over, with the token never moving. Its own
 * transaction also means the claim is committed before the email is attempted, so a duplicate delivery finds the
 * row and stops.
 */
@Component
@RequiredArgsConstructor
public class SentNotificationLedger {

    private final SentNotificationRepository sentNotifications;

    /**
     * @return {@code false} when this notification was already recorded
     * @throws org.springframework.dao.DataIntegrityViolationException when another thread or instance records it
     *         between the check and the insert - the caller treats that as "already sent"
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean claim(String eventId, String channel) {
        if (sentNotifications.existsById(SentNotification.keyOf(eventId, channel))) {
            return false;
        }
        // Flushed inside this transaction so the unique-key race surfaces here and not at some later commit.
        sentNotifications.saveAndFlush(SentNotification.of(eventId, channel, Instant.now()));
        return true;
    }
}
