package com.clinic.c46.clinical.patient.domain.aggregate;

import com.clinic.c46.clinical.patient.domain.command.DeletePatientCommand;
import com.clinic.c46.clinical.patient.domain.command.RegisterPatientCommand;
import com.clinic.c46.clinical.patient.domain.event.PatientContactUpdatedEvent;
import com.clinic.c46.clinical.contract.event.PatientCreatedEvent;
import com.clinic.c46.clinical.contract.event.PatientDeletedEvent;
import com.clinic.c46.clinical.contract.event.PatientRegisteredEvent;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.axonframework.test.aggregate.FixtureConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PatientAggregateTest {

    private final FixtureConfiguration<PatientAggregate> fixture = new AggregateTestFixture<>(PatientAggregate.class);

    private static RegisterPatientCommand register(String email) {
        return new RegisterPatientCommand("p1", "An", "0900000000", email, null, null, null);
    }

    private static PatientCreatedEvent created(String email) {
        return new PatientCreatedEvent("p1", "An", "0900000000", email);
    }

    @Test
    @DisplayName("Registering an unknown patient creates the record and acknowledges it")
    void createsTheRecord() {
        fixture.givenNoPriorActivity()
                .when(register("an@example.com"))
                .expectEvents(created("an@example.com"), new PatientRegisteredEvent("p1", null, null, null));
    }

    @Test
    @DisplayName("Registering the same patient again only acknowledges")
    void registeringTwiceIsSafe() {
        fixture.given(created("an@example.com"))
                .when(register("an@example.com"))
                .expectEvents(new PatientRegisteredEvent("p1", null, null, null));
    }

    @Test
    @DisplayName("A newer email replaces the stored one")
    void takesTheNewEmail() {
        fixture.given(created("an@example.com"))
                .when(register("new@example.com"))
                .expectEvents(new PatientContactUpdatedEvent("p1", "An", "0900000000", "new@example.com"),
                        new PatientRegisteredEvent("p1", null, null, null));
    }

    @Test
    @DisplayName("A deleted patient who books again is restored")
    void restoresADeletedPatient() {
        fixture.given(created("an@example.com"), new PatientDeletedEvent("p1"))
                .when(register("an@example.com"))
                .expectEvents(created("an@example.com"), new PatientRegisteredEvent("p1", null, null, null));
    }

    @Test
    @DisplayName("Deleting a deleted patient does nothing")
    void deletingTwiceIsSafe() {
        fixture.given(created("an@example.com"), new PatientDeletedEvent("p1"))
                .when(new DeletePatientCommand("p1"))
                .expectNoEvents();
    }
}
