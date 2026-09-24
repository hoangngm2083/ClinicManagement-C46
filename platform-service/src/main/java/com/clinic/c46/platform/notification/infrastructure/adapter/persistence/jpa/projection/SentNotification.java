package com.clinic.c46.platform.notification.infrastructure.adapter.persistence.jpa.projection;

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
 * <p>{@code eventId} is the Axon event identifier, not a business id: two different notification kinds can
 * legitimately be triggered by two different events for the same appointment/invoice/exam, but the SAME event
 * must never cause two sends across restarts or redeliveries.
 */
@Entity
@Table(name = "sent_notification")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class SentNotification {

    @Id
    private String eventId;

    private String channel;

    private Instant sentAt;
}
