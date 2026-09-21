package com.clinic.c46.booking.appointment.application.scheduler;

import com.clinic.c46.booking.appointment.domain.command.CreateSlotCommand;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Creates one examination slot, with retry that actually works.
 *
 * <p>Must stay a separate bean: called from {@code CreateSlotScheduler} via {@code this.xxx()}
 * the call would bypass the AOP proxy and silently disable {@code @Retryable}.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SlotCreator {

    /** Max attempts when creating a slot. */
    public static final int MAX_ATTEMPTS = 3;

    private final CommandGateway commandGateway;

    @Value("${slot.creation.default-max-quantity:50}")
    private int defaultMaxQuantity;

    /** Sends {@link CreateSlotCommand}; transient failures are retried up to {@link #MAX_ATTEMPTS} times. */
    @Retryable(
            maxAttempts = MAX_ATTEMPTS,
            backoff = @Backoff(delay = 1000, multiplier = 2),
            retryFor = {Exception.class}
    )
    public void createSlot(LocalDate date, int shift, String medicalPackageId) {
        String slotId = UUID.randomUUID().toString();

        CreateSlotCommand command = CreateSlotCommand.builder()
                .slotId(slotId)
                .date(date)
                .shift(shift)
                .medicalPackageId(medicalPackageId)
                .maxQuantity(defaultMaxQuantity)
                .build();

        commandGateway.send(command)
                .thenAccept(result -> log.trace("Successfully created slot: {}", slotId))
                .join(); // block so the exception surfaces for @Retryable
    }

    /** Runs when attempts are exhausted; swallows so the scheduler continues with the other slots. */
    @Recover
    public void recoverFromSlotCreationFailure(Exception e, LocalDate date, int shift, String medicalPackageId) {
        log.error("All retry attempts exhausted for slot creation. Date: {}, Shift: {}, Package: {}. "
                + "Manual intervention required.", date, shift, medicalPackageId, e);
        // TODO: persist failed slot creations to a dedicated table for manual retry
    }
}
