package com.clinic.c46.clinical.patient.domain.aggregate;

import com.clinic.c46.clinical.patient.domain.command.DeletePatientCommand;
import com.clinic.c46.clinical.patient.domain.command.RegisterPatientCommand;
import com.clinic.c46.clinical.patient.domain.event.PatientContactUpdatedEvent;
import com.clinic.c46.clinical.contract.event.PatientCreatedEvent;
import com.clinic.c46.clinical.contract.event.PatientDeletedEvent;
import com.clinic.c46.clinical.contract.event.PatientRegisteredEvent;
import lombok.NoArgsConstructor;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateCreationPolicy;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.modelling.command.AggregateRoot;
import org.axonframework.modelling.command.CreationPolicy;
import org.axonframework.spring.stereotype.Aggregate;

@Aggregate
@AggregateRoot(type = "PatientAggregate")
@NoArgsConstructor
public class PatientAggregate {

    @AggregateIdentifier
    private String patientId;
    private String email;
    private boolean active;

    @CommandHandler
    @CreationPolicy(AggregateCreationPolicy.CREATE_IF_MISSING)
    public void handle(RegisterPatientCommand command) {
        if (!active) {
            // A new patient, or a deleted one coming back.
            AggregateLifecycle.apply(new PatientCreatedEvent(command.patientId(), command.name(), command.phone(),
                    command.email()));
        } else if (command.email() != null && !command.email().equals(email)) {
            AggregateLifecycle.apply(new PatientContactUpdatedEvent(command.patientId(), command.name(),
                    command.phone(), command.email()));
        }
        AggregateLifecycle.apply(new PatientRegisteredEvent(command.patientId(),
                command.bookedPatientId(), command.bookingId(), command.appointmentId()));
    }

    @CommandHandler
    public void handle(DeletePatientCommand command) {
        if (active) {
            AggregateLifecycle.apply(new PatientDeletedEvent(command.patientId()));
        }
    }

    @EventSourcingHandler
    public void on(PatientCreatedEvent event) {
        this.patientId = event.patientId();
        this.email = event.email();
        this.active = true;
    }

    @EventSourcingHandler
    public void on(PatientContactUpdatedEvent event) {
        this.email = event.email();
    }

    @EventSourcingHandler
    public void on(PatientDeletedEvent event) {
        this.active = false;
    }
}
