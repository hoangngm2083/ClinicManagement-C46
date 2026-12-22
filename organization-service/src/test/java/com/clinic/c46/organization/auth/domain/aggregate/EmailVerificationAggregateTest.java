package com.clinic.c46.organization.auth.domain.aggregate;

import com.clinic.c46.organization.auth.domain.command.StartEmailVerificationCommand;
import com.clinic.c46.organization.auth.domain.event.EmailVerificationStartedEvent;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.axonframework.test.aggregate.FixtureConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EmailVerificationAggregateTest {

    private static final String VERIFICATION_ID = "verification-1";
    private static final String EMAIL = "a@example.com";

    private FixtureConfiguration<EmailVerificationAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(EmailVerificationAggregate.class);
    }

    private static StartEmailVerificationCommand start() {
        return StartEmailVerificationCommand.builder().verificationId(VERIFICATION_ID).email(EMAIL).build();
    }

    private static EmailVerificationStartedEvent started() {
        return EmailVerificationStartedEvent.builder().verificationId(VERIFICATION_ID).email(EMAIL).build();
    }

    @Test
    @DisplayName("Starting verification applies EmailVerificationStartedEvent, which carries no OTP")
    void startsVerification() {
        fixture.givenNoPriorActivity()
                .when(start())
                .expectSuccessfulHandlerExecution()
                .expectEvents(started());
    }

    @Test
    @DisplayName("A redelivered request for the same verificationId succeeds without emitting a second event")
    void redeliveredRequestIsANoOp() {
        fixture.given(started())
                .when(start())
                .expectSuccessfulHandlerExecution()
                .expectNoEvents();
    }
}
