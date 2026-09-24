package com.clinic.c46.organization.auth.domain.aggregate;

import com.clinic.c46.organization.auth.domain.command.StartEmailVerificationCommand;
import com.clinic.c46.organization.auth.domain.event.EmailVerificationStartedEvent;
import com.clinic.c46.organization.auth.domain.service.OtpGenerator;
import org.axonframework.eventsourcing.eventstore.EventStoreException;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.axonframework.test.aggregate.FixtureConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EmailVerificationAggregateTest {

    private static final String VERIFICATION_ID = "verification-1";
    private static final String EMAIL = "a@example.com";
    private static final String CODE = "123456";

    private FixtureConfiguration<EmailVerificationAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(EmailVerificationAggregate.class);
        fixture.registerInjectableResource((OtpGenerator) () -> CODE);
    }

    private static StartEmailVerificationCommand start() {
        return StartEmailVerificationCommand.builder().verificationId(VERIFICATION_ID).email(EMAIL).build();
    }

    @Test
    @DisplayName("Starting verification generates the OTP and applies EmailVerificationStartedEvent")
    void startsVerification() {
        fixture.givenNoPriorActivity()
                .when(start())
                .expectSuccessfulHandlerExecution()
                .expectEvents(EmailVerificationStartedEvent.builder()
                        .verificationId(VERIFICATION_ID).email(EMAIL).code(CODE).build());
    }

    /**
     * {@link AggregateTestFixture}'s in-memory event store throws {@link EventStoreException} for this sequence
     * conflict; the real {@code AxonServerCommandBus} throws {@link org.axonframework.modelling.command.ConcurrencyException}
     * instead (AxonServer error codes INVALID_EVENT_SEQUENCE / CONCURRENCY_EXCEPTION - see {@code ErrorCode} in
     * axon-server-connector). {@link EmailVerificationPolicyTest} is what proves the production catch type.
     */
    @Test
    @DisplayName("A redelivered request for the same verificationId is rejected, not restarted")
    void rejectsARedeliveredRequest() {
        fixture.given(EmailVerificationStartedEvent.builder()
                        .verificationId(VERIFICATION_ID).email(EMAIL).code(CODE).build())
                .when(start())
                .expectException(EventStoreException.class);
    }
}
