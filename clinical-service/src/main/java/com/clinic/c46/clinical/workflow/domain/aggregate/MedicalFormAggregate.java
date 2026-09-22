package com.clinic.c46.clinical.workflow.domain.aggregate;

import org.axonframework.modelling.command.AggregateRoot;
import com.clinic.c46.clinical.workflow.domain.command.CompleteMedicalFormCommand;
import com.clinic.c46.clinical.workflow.domain.command.CreateMedicalFormCommand;
import com.clinic.c46.clinical.workflow.domain.event.MedicalFormCompletedEvent;
import com.clinic.c46.clinical.workflow.domain.event.MedicalFormCreatedEvent;
import lombok.NoArgsConstructor;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

import java.util.HashSet;
import java.util.Set;

@Aggregate
@AggregateRoot(type = "MedicalFormAggregate")
@NoArgsConstructor
public class MedicalFormAggregate {
    @AggregateIdentifier
    private String medicalFormId;
    private String patientId;
    private String invoiceId;
    private String examinationId;
    private Set<String> packageIds = new HashSet<>();
    private MedicalFormStatus status;
    private String createdByStaffId;

    @CommandHandler
    public MedicalFormAggregate(CreateMedicalFormCommand cmd) {

        AggregateLifecycle.apply(MedicalFormCreatedEvent.builder()
                .medicalFormId(cmd.medicalFormId())
                .patientId(cmd.patientId())
                .invoiceId(cmd.invoiceId())
                .examinationId(cmd.examinationId())
                .packageIds(Set.copyOf(cmd.packageIds()))
                .status(MedicalFormStatus.CREATED.name())
                .createdByStaffId(cmd.createdByStaffId())
                .build());
    }

    @EventSourcingHandler
    public void on(MedicalFormCreatedEvent event) {
        this.medicalFormId = event.medicalFormId();
        this.patientId = event.patientId();
        this.invoiceId = event.invoiceId();
        this.packageIds = Set.copyOf(event.packageIds());
        this.examinationId = event.examinationId();
        this.status = MedicalFormStatus.valueOf(event.status());
        this.createdByStaffId = event.createdByStaffId();
    }

    @CommandHandler
    public void handle(CompleteMedicalFormCommand cmd) {
        AggregateLifecycle.apply(MedicalFormCompletedEvent.builder()
                .medicalFormId(cmd.medicalFormId())
                .status(MedicalFormStatus.COMPLETED.name())
                .build());
    }

    @EventSourcingHandler
    public void on(MedicalFormCompletedEvent event) {
        this.status = MedicalFormStatus.valueOf(event.status());
    }

}
