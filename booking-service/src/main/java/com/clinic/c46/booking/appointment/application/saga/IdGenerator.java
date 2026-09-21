package com.clinic.c46.booking.appointment.application.saga;

import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Generates ids for saga steps.
 *
 * <p>Extracted from the saga so it can be tested deterministically, and to keep a
 * non-deterministic source out of code that Axon may replay.
 */
@FunctionalInterface
public interface IdGenerator {

    String newId();

    @Component
    class UuidIdGenerator implements IdGenerator {
        @Override
        public String newId() {
            return UUID.randomUUID().toString();
        }
    }
}
