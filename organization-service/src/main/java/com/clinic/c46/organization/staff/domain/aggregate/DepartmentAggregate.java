package com.clinic.c46.organization.staff.domain.aggregate;

import org.axonframework.modelling.command.AggregateRoot;
import com.clinic.c46.organization.contract.event.DepartmentCreatedEvent;
import com.clinic.c46.organization.contract.event.DepartmentDeletedEvent;
import com.clinic.c46.organization.staff.domain.command.CreateDepartmentCommand;
import com.clinic.c46.organization.staff.domain.command.DeleteDepartmentCommand;
import lombok.NoArgsConstructor;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

@Aggregate
@AggregateRoot(type = "DepartmentAggregate")
@NoArgsConstructor()
public class DepartmentAggregate {

    @AggregateIdentifier
    private String departmentId;
    private String name;
    private String description;

    @CommandHandler
    public DepartmentAggregate(CreateDepartmentCommand cmd) {
        AggregateLifecycle.apply(DepartmentCreatedEvent.builder()
                .departmentId(cmd.departmentId())
                .departmentName(cmd.name())
                .description(cmd.description())
                .build());
    }

    @EventSourcingHandler
    public void on(DepartmentCreatedEvent event) {
        this.departmentId = event.departmentId();
        this.name = event.departmentName();
        this.description = event.description();
    }

    @CommandHandler
    public void handle(DeleteDepartmentCommand cmd) {
        // emit deleted event
        AggregateLifecycle.apply(DepartmentDeletedEvent.builder()
                .departmentId(cmd.departmentId())
                .build());
    }

    @EventSourcingHandler
    public void on(DepartmentDeletedEvent event) {
        AggregateLifecycle.markDeleted();
    }
}

