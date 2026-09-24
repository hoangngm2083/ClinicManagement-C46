package com.clinic.c46.platform.notification.application.service.notification;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.clinic.c46.platform.notification.application.port.out.SentNotificationRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NotificationDeduplicationGuardTest {

    private SentNotificationRepository sentNotifications;
    private NotificationDeduplicationGuard guard;

    @BeforeEach
    void setUp() {
        sentNotifications = mock(SentNotificationRepository.class);
        guard = new NotificationDeduplicationGuard(sentNotifications);
    }

    @Test
    @DisplayName("A fresh event is sent and recorded")
    void sendsAndRecordsAFreshEvent() {
        when(sentNotifications.existsById(anyString())).thenReturn(false);
        AtomicInteger sent = new AtomicInteger();

        guard.sendOnce("event-1", "appointment-confirmation", Instant.now(), sent::incrementAndGet);

        org.assertj.core.api.Assertions.assertThat(sent.get()).isEqualTo(1);
        verify(sentNotifications).save(any());
    }

    @Test
    @DisplayName("A redelivered event (already recorded) is not sent again")
    void doesNotResendARecordedEvent() {
        when(sentNotifications.existsById("event-1")).thenReturn(true);
        AtomicInteger sent = new AtomicInteger();

        guard.sendOnce("event-1", "appointment-confirmation", Instant.now(), sent::incrementAndGet);

        org.assertj.core.api.Assertions.assertThat(sent.get()).isZero();
        verify(sentNotifications, never()).save(any());
    }

    @Test
    @DisplayName("An event older than 24h is never sent, even if not recorded")
    void neverSendsAStaleEvent() {
        when(sentNotifications.existsById(anyString())).thenReturn(false);
        AtomicInteger sent = new AtomicInteger();
        Instant staleTimestamp = Instant.now().minus(Duration.ofHours(25));

        guard.sendOnce("event-old", "appointment-confirmation", staleTimestamp, sent::incrementAndGet);

        org.assertj.core.api.Assertions.assertThat(sent.get()).isZero();
        verify(sentNotifications, never()).existsById(anyString());
        verify(sentNotifications, never()).save(any());
    }
}
