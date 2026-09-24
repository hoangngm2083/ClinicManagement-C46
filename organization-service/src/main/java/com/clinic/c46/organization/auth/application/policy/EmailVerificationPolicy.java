package com.clinic.c46.organization.auth.application.policy;

import com.clinic.c46.booking.contract.event.EmailVerificationRequestedEvent;
import com.clinic.c46.organization.auth.domain.command.StartEmailVerificationCommand;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.modelling.command.ConcurrencyException;
import org.springframework.stereotype.Component;

/**
 * Reacts to booking's {@link EmailVerificationRequestedEvent} with an internal command targeting
 * {@code EmailVerificationAggregate}. The aggregate id is booking's {@code verificationId}, so a redelivered
 * event tries to create the same aggregate twice; Axon Server rejects the second append with error code
 * INVALID_EVENT_SEQUENCE or CONCURRENCY_EXCEPTION, which {@code AxonServerCommandBus} surfaces as
 * {@link ConcurrencyException} (see {@code ErrorCode} in axon-server-connector) - caught here so the event is
 * not parked in the dead-letter queue over a duplicate we already handled.
 *
 * <p>This processing group is new, but so is {@link EmailVerificationRequestedEvent}: at the point this ships
 * there is no prior history of it in the store, so an ordinary tail token has nothing to replay.
 */
@Component
@RequiredArgsConstructor
@Slf4j
@ProcessingGroup("identity-email-verification-policy")
public class EmailVerificationPolicy {

    private final CommandGateway commandGateway;

    @EventHandler
    public void on(EmailVerificationRequestedEvent event) {
        try {
            commandGateway.sendAndWait(StartEmailVerificationCommand.builder()
                    .verificationId(event.verificationId())
                    .email(event.email())
                    .build());
        } catch (ConcurrencyException e) {
            log.info("Email verification {} already started, ignoring redelivered request", event.verificationId());
        }
    }
}
