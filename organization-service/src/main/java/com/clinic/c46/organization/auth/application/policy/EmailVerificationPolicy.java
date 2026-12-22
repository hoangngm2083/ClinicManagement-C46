package com.clinic.c46.organization.auth.application.policy;

import com.clinic.c46.booking.contract.event.EmailVerificationRequestedEvent;
import com.clinic.c46.organization.auth.domain.command.StartEmailVerificationCommand;
import com.clinic.c46.organization.contract.event.EmailVerificationFailedEvent;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.gateway.EventGateway;
import org.springframework.stereotype.Component;

/**
 * Reacts to booking's {@link EmailVerificationRequestedEvent} with an internal command targeting
 * {@code EmailVerificationAggregate}. A redelivered event sends the same command twice; the aggregate treats the
 * second one as a no-op, which is why nothing is caught for that case here - a store-level rejection would reach
 * this thread as a {@code CommandExecutionException} and be indistinguishable from a real failure.
 *
 * <p>A genuine failure must be reported, not just logged: booking's saga is blocked on
 * {@code EmailVerifiedEvent}/{@code EmailVerificationFailedEvent} and would otherwise sit there until its
 * ten-minute deadline. The send is also bounded, so a silent Axon Server cannot hold this group's only thread.
 *
 * <p>This processing group is new, but so is {@link EmailVerificationRequestedEvent}: at the point this ships
 * there is no prior history of it in the store, so an ordinary tail token has nothing to replay.
 */
@Component
@RequiredArgsConstructor
@Slf4j
@ProcessingGroup("identity-email-verification-policy")
public class EmailVerificationPolicy {

    private static final long COMMAND_TIMEOUT_SECONDS = 30;

    private final CommandGateway commandGateway;
    private final EventGateway eventGateway;

    @EventHandler
    public void on(EmailVerificationRequestedEvent event) {
        try {
            commandGateway.sendAndWait(StartEmailVerificationCommand.builder()
                    .verificationId(event.verificationId())
                    .email(event.email())
                    .build(), COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (RuntimeException e) {
            // Reported, not rethrown: the requester needs an answer now, and a DLQ retry would start a
            // verification for a booking that has already been rolled back.
            log.error("[EmailVerificationPolicy] Could not start verification {}", event.verificationId(), e);
            eventGateway.publish(EmailVerificationFailedEvent.builder()
                    .verificationId(event.verificationId())
                    .email(event.email())
                    .reason("START_VERIFICATION_FAILED")
                    .build());
        }
    }
}
