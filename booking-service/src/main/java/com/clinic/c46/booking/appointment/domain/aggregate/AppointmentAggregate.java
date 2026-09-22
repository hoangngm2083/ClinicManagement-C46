package com.clinic.c46.booking.appointment.domain.aggregate;


import org.axonframework.modelling.command.AggregateRoot;
import com.clinic.c46.booking.appointment.domain.command.CreateAppointmentCommand;
import com.clinic.c46.booking.appointment.domain.command.DeleteAppointmentCommand;
import com.clinic.c46.booking.appointment.domain.command.UpdateAppointmentStateCommand;
import com.clinic.c46.booking.appointment.domain.enums.AppointmentState;
import com.clinic.c46.booking.appointment.domain.event.AppointmentCreatedEvent;
import com.clinic.c46.booking.appointment.domain.event.AppointmentDeletedEvent;
import com.clinic.c46.booking.appointment.domain.event.AppointmentStateUpdatedEvent;
import lombok.NoArgsConstructor;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

@NoArgsConstructor
@Aggregate
@AggregateRoot(type = "AppointmentAggregate")
public class AppointmentAggregate {
    @AggregateIdentifier
    private String appointmentId;
    private String patientId;
    private String slotId;
    private AppointmentState state;


    @CommandHandler
    public AppointmentAggregate(CreateAppointmentCommand cmd) {
        AppointmentCreatedEvent appointmentCreatedEvent = AppointmentCreatedEvent.builder()
                .appointmentId(cmd.appointmentId())
                .patientId(cmd.patientId())
                .slotId(cmd.slotId())
                .state(AppointmentState.CREATED.name())
                .build();

        AggregateLifecycle.apply(appointmentCreatedEvent);
    }

    @EventSourcingHandler
    public void on(AppointmentCreatedEvent event) {
        this.appointmentId = event.appointmentId();
        this.patientId = event.patientId();
        this.slotId = event.slotId();
        this.state = AppointmentState.valueOf(event.state());
    }

    @CommandHandler
    public void handle(UpdateAppointmentStateCommand cmd) {

        AggregateLifecycle.apply(AppointmentStateUpdatedEvent.builder()
                .appointmentId(this.appointmentId)
                .newState(cmd.newState())
                .build());
    }

    @EventSourcingHandler
    public void on(AppointmentStateUpdatedEvent event) {
        this.state = AppointmentState.valueOf(event.newState());
    }

    @CommandHandler
    public void handle(DeleteAppointmentCommand cmd) {
        AggregateLifecycle.apply(new AppointmentDeletedEvent(this.appointmentId));
    }

    @EventSourcingHandler
    public void on(AppointmentDeletedEvent event) {
        AggregateLifecycle.markDeleted();
    }

    @CommandHandler
    public void handle(com.clinic.c46.booking.appointment.domain.command.MarkAppointmentAsRemindedCommand cmd) {
        AggregateLifecycle.apply(new com.clinic.c46.booking.appointment.domain.event.AppointmentRemindedEvent(this.appointmentId));
    }

    @EventSourcingHandler
    public void on(com.clinic.c46.booking.appointment.domain.event.AppointmentRemindedEvent event) {
        // No state change needed in aggregate for now, but good practice to have handler
    }

}
