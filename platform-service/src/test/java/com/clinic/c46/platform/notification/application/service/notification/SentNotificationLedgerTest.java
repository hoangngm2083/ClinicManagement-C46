package com.clinic.c46.platform.notification.application.service.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.clinic.c46.platform.notification.application.port.out.SentNotificationRepository;
import com.clinic.c46.platform.notification.infrastructure.adapter.persistence.jpa.projection.SentNotification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SentNotificationLedgerTest {

    private SentNotificationRepository repository;
    private SentNotificationLedger ledger;

    @BeforeEach
    void setUp() {
        repository = mock(SentNotificationRepository.class);
        ledger = new SentNotificationLedger(repository);
    }

    @Test
    @DisplayName("An unrecorded notification is claimed and written")
    void claimsAnUnrecordedNotification() {
        when(repository.existsById("event-1:invoice-receipt")).thenReturn(false);

        assertThat(ledger.claim("event-1", "invoice-receipt")).isTrue();

        verify(repository).saveAndFlush(any());
    }

    @Test
    @DisplayName("A recorded notification is refused without a second write")
    void refusesARecordedNotification() {
        when(repository.existsById("event-1:invoice-receipt")).thenReturn(true);

        assertThat(ledger.claim("event-1", "invoice-receipt")).isFalse();

        verify(repository, never()).saveAndFlush(any());
    }

    /** Two notification kinds may legitimately react to one event, so the channel has to be part of the key. */
    @Test
    @DisplayName("The same event on a different channel is a different claim")
    void theChannelIsPartOfTheKey() {
        when(repository.existsById("event-1:invoice-receipt")).thenReturn(true);
        when(repository.existsById("event-1:exam-result")).thenReturn(false);

        assertThat(ledger.claim("event-1", "invoice-receipt")).isFalse();
        assertThat(ledger.claim("event-1", "exam-result")).isTrue();
        assertThat(SentNotification.keyOf("event-1", "exam-result")).isEqualTo("event-1:exam-result");
    }
}
