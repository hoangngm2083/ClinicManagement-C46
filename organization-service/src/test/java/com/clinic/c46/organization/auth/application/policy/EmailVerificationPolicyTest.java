package com.clinic.c46.organization.auth.application.policy;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.clinic.c46.booking.contract.event.EmailVerificationRequestedEvent;
import com.clinic.c46.organization.auth.domain.command.StartEmailVerificationCommand;
import com.clinic.c46.organization.contract.event.EmailVerificationFailedEvent;
import java.util.concurrent.TimeUnit;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.eventhandling.gateway.EventGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EmailVerificationPolicyTest {

    private static final String VERIFICATION_ID = "verification-1";
    private static final String EMAIL = "a@example.com";

    private CommandGateway commandGateway;
    private EventGateway eventGateway;
    private EmailVerificationPolicy policy;

    @BeforeEach
    void setUp() {
        commandGateway = mock(CommandGateway.class);
        eventGateway = mock(EventGateway.class);
        policy = new EmailVerificationPolicy(commandGateway, eventGateway);
    }

    private static EmailVerificationRequestedEvent requested() {
        return EmailVerificationRequestedEvent.builder().verificationId(VERIFICATION_ID).email(EMAIL).build();
    }

    @Test
    @DisplayName("Dispatches an internal StartEmailVerificationCommand for the request, with a timeout")
    void dispatchesTheInternalCommand() {
        policy.on(requested());

        verify(commandGateway).sendAndWait(StartEmailVerificationCommand.builder()
                .verificationId(VERIFICATION_ID).email(EMAIL).build(), 30L, TimeUnit.SECONDS);
        verify(eventGateway, never()).publish(any(Object[].class));
    }

    @Test
    @DisplayName("A redelivered request is dispatched again and the aggregate decides, nothing is reported failed")
    void redeliveredRequestIsDispatchedAgain() {
        policy.on(requested());
        assertThatCode(() -> policy.on(requested())).doesNotThrowAnyException();

        verify(commandGateway, times(2)).sendAndWait(any(), anyLong(), any(TimeUnit.class));
        verify(eventGateway, never()).publish(any(Object[].class));
    }

    /**
     * A failure arrives as {@link CommandExecutionException} whatever it started as, so the only thing the policy
     * can do is report it - booking's saga is waiting on an answer, not on a timeout.
     */
    @Test
    @DisplayName("A failed command is reported as EmailVerificationFailedEvent instead of reaching the DLQ")
    void failedCommandIsReported() {
        when(commandGateway.sendAndWait(any(), anyLong(), any(TimeUnit.class)))
                .thenThrow(new CommandExecutionException("boom", null));

        assertThatCode(() -> policy.on(requested())).doesNotThrowAnyException();

        verify(eventGateway).publish(EmailVerificationFailedEvent.builder()
                .verificationId(VERIFICATION_ID).email(EMAIL).reason("START_VERIFICATION_FAILED").build());
    }
}
