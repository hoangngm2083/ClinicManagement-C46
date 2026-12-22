package com.clinic.c46.platform.notification.application.service.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class NotificationDeduplicationGuardTest {

    private SentNotificationLedger ledger;
    private NotificationDeduplicationGuard guard;

    @BeforeEach
    void setUp() {
        ledger = mock(SentNotificationLedger.class);
        guard = new NotificationDeduplicationGuard(ledger);
    }

    @Test
    @DisplayName("A fresh event is claimed and sent")
    void sendsAFreshEvent() {
        when(ledger.claim("event-1", "appointment-confirmation")).thenReturn(true);
        AtomicInteger sent = new AtomicInteger();

        guard.sendOnce("event-1", "appointment-confirmation", Instant.now(), sent::incrementAndGet);

        assertThat(sent.get()).isEqualTo(1);
    }

    @Test
    @DisplayName("A redelivered event (already claimed) is not sent again")
    void doesNotResendAClaimedEvent() {
        when(ledger.claim("event-1", "appointment-confirmation")).thenReturn(false);
        AtomicInteger sent = new AtomicInteger();

        guard.sendOnce("event-1", "appointment-confirmation", Instant.now(), sent::incrementAndGet);

        assertThat(sent.get()).isZero();
    }

    @Test
    @DisplayName("An event claimed concurrently by another thread is not sent again either")
    void doesNotResendOnAConcurrentClaim() {
        when(ledger.claim(anyString(), anyString()))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));
        AtomicInteger sent = new AtomicInteger();

        assertThatCode(() -> guard.sendOnce("event-1", "channel", Instant.now(), sent::incrementAndGet))
                .doesNotThrowAnyException();

        assertThat(sent.get()).isZero();
    }

    @Test
    @DisplayName("An event older than 24h is never sent, and is not even claimed")
    void neverSendsAStaleEvent() {
        AtomicInteger sent = new AtomicInteger();
        Instant staleTimestamp = Instant.now().minus(Duration.ofHours(25));

        guard.sendOnce("event-old", "appointment-confirmation", staleTimestamp, sent::incrementAndGet);

        assertThat(sent.get()).isZero();
        verify(ledger, never()).claim(anyString(), anyString());
    }

    /**
     * The caller is an event handler inside the processor's transaction. If a broken email threw out of here, that
     * transaction would fail at commit on every retry and the token would stop moving for every notification.
     */
    @Test
    @DisplayName("A failing send does not escape the guard")
    void aFailingSendIsContained() {
        when(ledger.claim(anyString(), anyString())).thenReturn(true);

        assertThatCode(() -> guard.sendOnce("event-1", "channel", Instant.now(), () -> {
            throw new IllegalStateException("SMTP 550");
        })).doesNotThrowAnyException();
    }
}
