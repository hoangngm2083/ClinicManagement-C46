package com.clinic.c46.organization.auth.application.policy;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.clinic.c46.booking.contract.event.EmailVerificationRequestedEvent;
import com.clinic.c46.organization.auth.domain.command.StartEmailVerificationCommand;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.modelling.command.ConcurrencyException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EmailVerificationPolicyTest {

    private static final String VERIFICATION_ID = "verification-1";
    private static final String EMAIL = "a@example.com";

    private CommandGateway commandGateway;
    private EmailVerificationPolicy policy;

    @BeforeEach
    void setUp() {
        commandGateway = mock(CommandGateway.class);
        policy = new EmailVerificationPolicy(commandGateway);
    }

    private static EmailVerificationRequestedEvent requested() {
        return EmailVerificationRequestedEvent.builder().verificationId(VERIFICATION_ID).email(EMAIL).build();
    }

    @Test
    @DisplayName("Dispatches an internal StartEmailVerificationCommand for the request")
    void dispatchesTheInternalCommand() {
        policy.on(requested());

        verify(commandGateway).sendAndWait(StartEmailVerificationCommand.builder()
                .verificationId(VERIFICATION_ID).email(EMAIL).build());
    }

    @Test
    @DisplayName("A redelivered request is retried against the aggregate, and the collision is swallowed")
    void redeliveredRequestIsIdempotent() {
        when(commandGateway.sendAndWait(any()))
                .thenReturn(null)
                .thenThrow(new ConcurrencyException("already started"));

        policy.on(requested());
        assertThatCode(() -> policy.on(requested())).doesNotThrowAnyException();

        verify(commandGateway, times(2)).sendAndWait(any());
    }
}
