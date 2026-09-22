package com.clinic.c46.booking.appointment.domain.aggregate;

import com.clinic.c46.booking.appointment.domain.command.DeleteAppointmentCommand;
import com.clinic.c46.booking.appointment.domain.command.UpdateAppointmentStateCommand;
import com.clinic.c46.booking.appointment.domain.event.AppointmentCreatedEvent;
import com.clinic.c46.booking.appointment.domain.event.AppointmentDeletedEvent;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.axonframework.test.aggregate.FixtureConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AppointmentAggregateDeleteTest {

    private static final String ID = "appointment-1";

    private FixtureConfiguration<AppointmentAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(AppointmentAggregate.class);
    }

    private static AppointmentCreatedEvent created() {
        return AppointmentCreatedEvent.builder()
                .appointmentId(ID).patientId("patient-1").slotId("slot-1").state("CREATED").build();
    }

    @Test
    @DisplayName("Deleting an existing appointment emits AppointmentDeletedEvent and ends the aggregate")
    void deleteEmitsEventAndMarksAggregateDeleted() {
        fixture.given(created())
                .when(new DeleteAppointmentCommand(ID))
                .expectEvents(new AppointmentDeletedEvent(ID))
                .expectMarkedDeleted();
    }

    @Test
    @DisplayName("A deleted appointment rejects further commands")
    void deletedAppointmentRejectsCommands() {
        fixture.given(created(), new AppointmentDeletedEvent(ID))
                .when(UpdateAppointmentStateCommand.builder().appointmentId(ID).newState("COMPLETED").build())
                .expectException(Exception.class);
    }
}
