package com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Counter contract for the {@link SlotView} read model.
 *
 * <p>The real invariant lives in {@code SlotAggregate}; a projection must never throw on a counter
 * (that freezes the processor), so it clamps instead - which also makes it replay-safe.
 */
class SlotViewTest {

    private static SlotView slot(int maxQuantity) {
        return new SlotView("slot-1", "pkg-1", 0, maxQuantity, LocalDate.of(2026, 1, 1));
    }

    @Test
    @DisplayName("a new slot starts with remaining == max")
    void newSlotStartsFull() {
        assertThat(slot(3).getRemainingQuantity()).isEqualTo(3);
    }

    @Nested
    @DisplayName("lock()")
    class Lock {

        @Test
        @DisplayName("decrements remaining by 1")
        void decrements() {
            SlotView s = slot(3);
            s.lock();
            assertThat(s.getRemainingQuantity()).isEqualTo(2);
        }

        @Test
        @DisplayName("never drops below 0 and never throws (replay-safe)")
        void clampsAtZeroWithoutThrowing() {
            SlotView s = slot(1);
            s.lock();
            s.lock();
            s.lock();
            assertThat(s.getRemainingQuantity()).isZero();
        }
    }

    @Nested
    @DisplayName("release()")
    class Release {

        @Test
        @DisplayName("increments remaining by 1 - restores a locked seat")
        void increments() {
            SlotView s = slot(3);
            s.lock();
            s.release();
            assertThat(s.getRemainingQuantity()).isEqualTo(3);
        }

        @Test
        @DisplayName("never exceeds max and never throws (replay-safe)")
        void clampsAtMaxWithoutThrowing() {
            SlotView s = slot(2);
            s.release();
            s.release();
            assertThat(s.getRemainingQuantity()).isEqualTo(2);
        }
    }

    @Test
    @DisplayName("lock then release returns to the original state")
    void lockThenReleaseIsIdentity() {
        SlotView s = slot(5);
        s.lock();
        s.lock();
        s.release();
        s.release();
        assertThat(s.getRemainingQuantity()).isEqualTo(5);
    }

    @Test
    @DisplayName("updateMaxQuantity shifts remaining by exactly the delta")
    void updateMaxQuantityShiftsRemainingByDelta() {
        SlotView s = slot(10);
        s.lock();
        s.lock(); // remaining = 8

        s.updateMaxQuantity(15, 5);

        assertThat(s.getMaxQuantity()).isEqualTo(15);
        assertThat(s.getRemainingQuantity()).isEqualTo(13);
    }
}
