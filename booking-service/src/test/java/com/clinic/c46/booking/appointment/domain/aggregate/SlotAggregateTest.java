package com.clinic.c46.booking.appointment.domain.aggregate;

import com.clinic.c46.booking.appointment.domain.command.CreateSlotCommand;
import com.clinic.c46.booking.appointment.domain.command.LockSlotCommand;
import com.clinic.c46.booking.appointment.domain.command.ReleaseFingerprintCommand;
import com.clinic.c46.booking.appointment.domain.command.ReleaseLockedSlotCommand;
import com.clinic.c46.booking.appointment.domain.event.FingerprintReleasedEvent;
import com.clinic.c46.booking.appointment.domain.event.LockedSlotReleasedEvent;
import com.clinic.c46.booking.appointment.domain.event.SlotCreatedEvent;
import com.clinic.c46.booking.appointment.domain.event.SlotLockedEvent;
import com.clinic.c46.booking.appointment.domain.exception.LockedSlotNotFound;
import com.clinic.c46.booking.appointment.domain.exception.SlotLockConflictException;
import com.clinic.c46.booking.appointment.domain.exception.SlotUnavailableException;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.axonframework.test.aggregate.FixtureConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

/**
 * Characterisation tests for the WRITE model of slot availability.
 *
 * <p>Baseline the projection must mirror: the aggregate is correct, so any divergence in the read
 * model is a projection bug.
 */
class SlotAggregateTest {

    private static final String SLOT_ID = "slot-1";
    private static final String PACKAGE_ID = "pkg-1";
    private static final LocalDate DATE = LocalDate.of(2026, 3, 10);

    private FixtureConfiguration<SlotAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(SlotAggregate.class);
    }

    private static SlotCreatedEvent created(int maxQuantity) {
        return SlotCreatedEvent.builder()
                .slotId(SLOT_ID).medicalPackageId(PACKAGE_ID).date(DATE).shift(0)
                .maxQuantity(maxQuantity).build();
    }

    private static SlotLockedEvent locked(String fingerprint) {
        return SlotLockedEvent.builder()
                .bookingId("booking-" + fingerprint).slotId(SLOT_ID).fingerprint(fingerprint)
                .name("Nguyen Van A").phone("0900000000").email("a@example.com").build();
    }

    private static LockSlotCommand lockCmd(String fingerprint) {
        return LockSlotCommand.builder()
                .slotId(SLOT_ID).bookingId("booking-" + fingerprint).fingerprint(fingerprint)
                .name("Nguyen Van A").phone("0900000000").email("a@example.com").build();
    }

    @Test
    @DisplayName("CreateSlotCommand emits SlotCreatedEvent")
    void createsSlot() {
        fixture.givenNoPriorActivity()
                .when(CreateSlotCommand.builder()
                        .slotId(SLOT_ID).medicalPackageId(PACKAGE_ID).date(DATE).shift(0)
                        .maxQuantity(2).build())
                .expectSuccessfulHandlerExecution()
                .expectEvents(created(2));
    }

    @Test
    @DisplayName("Capacity available -> LockSlotCommand succeeds")
    void locksWhenCapacityAvailable() {
        fixture.given(created(2))
                .when(lockCmd("fp-1"))
                .expectEvents(locked("fp-1"));
    }

    @Test
    @DisplayName("No capacity -> LockSlotCommand is rejected (aggregate invariant)")
    void rejectsLockWhenExhausted() {
        fixture.given(created(1), locked("fp-1"))
                .when(lockCmd("fp-2"))
                .expectException(SlotUnavailableException.class)
                .expectNoEvents();
    }

    @Test
    @DisplayName("Same fingerprint locking the same slot twice is rejected")
    void rejectsDuplicateFingerprint() {
        fixture.given(created(5), locked("fp-1"))
                .when(lockCmd("fp-1"))
                .expectException(SlotLockConflictException.class)
                .expectNoEvents();
    }

    @Test
    @DisplayName("ReleaseLockedSlotCommand frees the seat so it can be locked again")
    void releaseGivesTheCapacityBack() {
        fixture.given(created(1), locked("fp-1"),
                        LockedSlotReleasedEvent.builder().slotId(SLOT_ID).fingerprint("fp-1").build())
                .when(lockCmd("fp-2"))
                .expectEvents(locked("fp-2"));
    }

    @Test
    @DisplayName("Releasing an unknown fingerprint -> LockedSlotNotFound")
    void releaseUnknownFingerprintIsRejected() {
        fixture.given(created(2))
                .when(ReleaseLockedSlotCommand.builder().slotId(SLOT_ID).fingerprint("fp-unknown").build())
                .expectException(LockedSlotNotFound.class);
    }

    @Test
    @DisplayName("FingerprintReleased (successful booking) does NOT give the seat back")
    void confirmingBookingConsumesTheSlot() {
        fixture.given(created(1), locked("fp-1"),
                        FingerprintReleasedEvent.builder().slotId(SLOT_ID).fingerprint("fp-1").build())
                .when(lockCmd("fp-2"))
                .expectException(SlotUnavailableException.class);
    }

    @Test
    @DisplayName("ReleaseFingerprintCommand emits FingerprintReleasedEvent")
    void releaseFingerprintEmitsEvent() {
        fixture.given(created(2), locked("fp-1"))
                .when(ReleaseFingerprintCommand.builder().slotId(SLOT_ID).fingerprint("fp-1").build())
                .expectEvents(FingerprintReleasedEvent.builder().slotId(SLOT_ID).fingerprint("fp-1").build());
    }
}
