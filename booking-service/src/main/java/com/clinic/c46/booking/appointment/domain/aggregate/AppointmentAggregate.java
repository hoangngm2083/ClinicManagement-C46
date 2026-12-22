package com.clinic.c46.booking.appointment.domain.aggregate;


import org.axonframework.modelling.command.AggregateRoot;
import com.clinic.c46.booking.appointment.domain.command.AssignAppointmentPatientCommand;
import com.clinic.c46.booking.appointment.domain.command.CreateAppointmentCommand;
import com.clinic.c46.booking.appointment.domain.command.DeleteAppointmentCommand;
import com.clinic.c46.booking.appointment.domain.command.MarkAppointmentAsRemindedCommand;
import com.clinic.c46.booking.appointment.domain.command.UpdateAppointmentStateCommand;
import com.clinic.c46.booking.appointment.domain.enums.AppointmentState;
import com.clinic.c46.booking.appointment.domain.event.AppointmentDeletedEvent;
import com.clinic.c46.booking.appointment.domain.event.AppointmentPatientChangedEvent;
import com.clinic.c46.booking.appointment.domain.event.AppointmentStateUpdatedEvent;
import com.clinic.c46.booking.contract.event.AppointmentCreatedEvent;
import com.clinic.c46.booking.contract.event.AppointmentRemindedEvent;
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
    private boolean reminded;


    @CommandHandler
    public AppointmentAggregate(CreateAppointmentCommand cmd) {
        AppointmentCreatedEvent appointmentCreatedEvent = AppointmentCreatedEvent.builder()
                .appointmentId(cmd.appointmentId())
                .patientId(cmd.patientId())
                .slotId(cmd.slotId())
                .state(AppointmentState.CREATED.name())
                .patientName(cmd.patientName())
                .patientEmail(cmd.patientEmail())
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
    public void handle(AssignAppointmentPatientCommand cmd) {
        if (cmd.patientId().equals(this.patientId)) {
            return;
        }
        AggregateLifecycle.apply(new AppointmentPatientChangedEvent(this.appointmentId, cmd.patientId()));
    }

    @EventSourcingHandler
    public void on(AppointmentPatientChangedEvent event) {
        this.patientId = event.patientId();
    }

    @CommandHandler
    public void handle(DeleteAppointmentCommand cmd) {
        AggregateLifecycle.apply(new AppointmentDeletedEvent(this.appointmentId));
    }

    @EventSourcingHandler
    public void on(AppointmentDeletedEvent event) {
        AggregateLifecycle.markDeleted();
    }

    /**
     * Marks the appointment as reminded, at most once.
     *
     * <p>The guard is load-bearing: the sender retries on a lost command response, and platform dedupes the
     * reminder email per event identifier - a second {@code AppointmentRemindedEvent} would carry a new one and
     * slip straight through.
     */
    @CommandHandler
    public void handle(MarkAppointmentAsRemindedCommand cmd) {
        if (this.reminded) {
            return;
        }
        AggregateLifecycle.apply(new AppointmentRemindedEvent(this.appointmentId));
    }

    @EventSourcingHandler
    public void on(AppointmentRemindedEvent event) {
        this.reminded = true;
    }

}
