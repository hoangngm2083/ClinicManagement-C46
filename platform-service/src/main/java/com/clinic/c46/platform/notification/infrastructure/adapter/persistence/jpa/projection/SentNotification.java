package com.clinic.c46.platform.notification.infrastructure.adapter.persistence.jpa.projection;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Dedupe ledger for event-driven notifications (docs/refactor/03-step3-cross-bc-commands.md#3.3).
 *
 * <p>The key is {@code <eventId>:<channel>}, not the event id alone: the event id is what makes a redelivery
 * recognisable, and the channel is what keeps two different notifications that legitimately react to the same
 * event from cancelling each other out.
 */
@Entity
@Table(name = "sent_notification")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class SentNotification {

    /** {@code <eventId>:<channel>} - see {@link #keyOf(String, String)}. */
    @Id
    private String id;

    @Column(nullable = false)
    private String eventId;

    @Column(nullable = false)
    private String channel;

    private Instant sentAt;

    public static String keyOf(String eventId, String channel) {
        return eventId + ":" + channel;
    }

    public static SentNotification of(String eventId, String channel, Instant sentAt) {
        return new SentNotification(keyOf(eventId, channel), eventId, channel, sentAt);
    }
}
