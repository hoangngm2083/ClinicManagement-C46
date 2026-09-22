package com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projector;

import com.clinic.c46.booking.appointment.application.port.out.SlotViewRepository;
import com.clinic.c46.booking.appointment.domain.event.LockedSlotReleasedEvent;
import com.clinic.c46.booking.appointment.domain.event.SlotCreatedEvent;
import com.clinic.c46.booking.appointment.domain.event.SlotLockedEvent;
import com.clinic.c46.booking.appointment.domain.event.SlotMaxQuantityUpdatedEvent;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.SlotView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Regression suite for the slot availability read model.
 *
 * <p>Pins down that a released lock GIVES A SEAT BACK. Calling {@code lock()} there instead made
 * the read model drift permanently from {@code SlotAggregate}, and once the counter hit 0 it threw,
 * which froze every projection in the group.
 */
class SlotProjectionTest {

    private static final String SLOT_ID = "slot-1";
    private static final String PACKAGE_ID = "pkg-1";
    private static final LocalDate DATE = LocalDate.of(2026, 3, 10);

    private Map<String, SlotView> store;
    private SlotViewRepository repository;
    private SlotProjection projection;

    @BeforeEach
    void setUp() {
        store = new HashMap<>();
        repository = Mockito.mock(SlotViewRepository.class);
        when(repository.findById(anyString()))
                .thenAnswer(inv -> Optional.ofNullable(store.get(inv.getArgument(0, String.class))));
        when(repository.save(any(SlotView.class))).thenAnswer(inv -> {
            SlotView v = inv.getArgument(0, SlotView.class);
            store.put(v.getSlotId(), v);
            return v;
        });
        projection = new SlotProjection(repository);
    }

    private void givenSlotWithCapacity(int maxQuantity) {
        projection.on(SlotCreatedEvent.builder()
                .slotId(SLOT_ID)
                .medicalPackageId(PACKAGE_ID)
                .date(DATE)
                .shift(0)
                .maxQuantity(maxQuantity)
                .build());
    }

    private int remaining() {
        return store.get(SLOT_ID).getRemainingQuantity();
    }

    private static SlotLockedEvent locked(String fingerprint) {
        return SlotLockedEvent.builder()
                .bookingId("booking-" + fingerprint)
                .slotId(SLOT_ID)
                .fingerprint(fingerprint)
                .name("Nguyen Van A")
                .phone("0900000000")
                .email("a@example.com")
                .build();
    }

    private static LockedSlotReleasedEvent released(String fingerprint) {
        return LockedSlotReleasedEvent.builder().slotId(SLOT_ID).fingerprint(fingerprint).build();
    }

    @Test
    @DisplayName("SlotCreatedEvent initialises the view with remaining == max")
    void createdEventInitialisesCounter() {
        givenSlotWithCapacity(5);
        assertThat(remaining()).isEqualTo(5);
        assertThat(store.get(SLOT_ID).getMaxQuantity()).isEqualTo(5);
    }

    @Test
    @DisplayName("SlotLockedEvent holds a seat: remaining drops by 1")
    void lockedEventDecrementsCounter() {
        givenSlotWithCapacity(5);
        projection.on(locked("fp-1"));
        assertThat(remaining()).isEqualTo(4);
    }

    // --- C1: the actual bug -------------------------------------------------

    @Test
    @DisplayName("C1: LockedSlotReleasedEvent MUST give the seat back, not subtract again")
    void releasedEventRestoresTheSlot() {
        givenSlotWithCapacity(5);
        projection.on(locked("fp-1"));
        assertThat(remaining()).isEqualTo(4);

        projection.on(released("fp-1"));

        // before the fix: 3, because it called lock() and subtracted again
        assertThat(remaining())
                .as("release must restore remaining to its value before the lock")
                .isEqualTo(5);
    }

    @Test
    @DisplayName("C1: repeated lock/release stays consistent with the write model")
    void lockAndReleaseSequenceStaysConsistent() {
        givenSlotWithCapacity(3);

        projection.on(locked("fp-1"));
        projection.on(locked("fp-2"));
        projection.on(locked("fp-3"));
        assertThat(remaining()).isZero();

        // hai booking timeout -> saga compensation phat LockedSlotReleasedEvent
        projection.on(released("fp-2"));
        projection.on(released("fp-3"));

        assertThat(remaining())
                .as("exactly 2 seats free, matching SlotAggregate.remainingQuantity")
                .isEqualTo(2);
    }

    @Test
    @DisplayName("C1: releasing an exhausted slot must not break the event processor")
    void releaseOnExhaustedSlotDoesNotThrow() {
        givenSlotWithCapacity(1);
        projection.on(locked("fp-1"));
        assertThat(remaining()).isZero();

        assertThatCode(() -> projection.on(released("fp-1"))).doesNotThrowAnyException();
        assertThat(remaining()).isEqualTo(1);
    }

    // --- replay / at-least-once safety --------------------------------------

    @Test
    @DisplayName("Replay: a duplicate LockedSlotReleasedEvent never pushes remaining above max")
    void duplicateReleaseIsClamped() {
        givenSlotWithCapacity(2);
        projection.on(locked("fp-1"));

        projection.on(released("fp-1"));
        projection.on(released("fp-1")); // redelivery sau crash / replay

        assertThat(remaining()).isEqualTo(2);
    }

    @Test
    @DisplayName("Replay: a duplicate SlotLockedEvent never goes negative and never throws")
    void duplicateLockIsClamped() {
        givenSlotWithCapacity(1);

        projection.on(locked("fp-1"));
        assertThatCode(() -> projection.on(locked("fp-2"))).doesNotThrowAnyException();

        assertThat(remaining()).isZero();
    }

    @Test
    @DisplayName("SlotMaxQuantityUpdatedEvent changes max and shifts remaining by the delta")
    void maxQuantityUpdateShiftsRemaining() {
        givenSlotWithCapacity(10);
        projection.on(locked("fp-1"));
        projection.on(locked("fp-2")); // remaining = 8

        projection.on(SlotMaxQuantityUpdatedEvent.builder()
                .slotId(SLOT_ID).oldMaxQuantity(10).newMaxQuantity(20).build());

        assertThat(store.get(SLOT_ID).getMaxQuantity()).isEqualTo(20);
        assertThat(remaining()).isEqualTo(18);
    }
}
