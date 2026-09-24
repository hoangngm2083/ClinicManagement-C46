package com.clinic.c46.organization.staff.infrastructure.adapter.persistence.jpa.projector;

import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.organization.contract.event.DoctorCreatedEvent;
import com.clinic.c46.organization.contract.event.DoctorDeletedEvent;
import com.clinic.c46.organization.contract.event.DoctorUpdatedEvent;
import com.clinic.c46.organization.staff.application.port.out.StaffViewRepository;
import com.clinic.c46.organization.contract.enums.Role;
import com.clinic.c46.organization.staff.domain.event.DayOffRequestedEvent;
import com.clinic.c46.organization.staff.domain.event.StaffCreatedEvent;
import com.clinic.c46.organization.staff.domain.event.StaffDeletedEvent;
import com.clinic.c46.organization.staff.domain.event.StaffInfoUpdatedEvent;
import com.clinic.c46.organization.staff.infrastructure.adapter.persistence.jpa.projection.StaffView;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.gateway.EventGateway;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
@ProcessingGroup("com.clinic.c46.identity.staff.application.listener")
public class StaffProjection {

    private final StaffViewRepository repository;
    private final EventGateway eventGateway;

    @EventHandler
    public void on(StaffCreatedEvent event) {
        log.info("Handling StaffCreatedEvent for staff ID: {}", event.staffId());
        StaffView staffView = new StaffView(event);
        repository.save(staffView);

        if (staffView.getRole()
                .equals(Role.DOCTOR)) {
            eventGateway.publish(DoctorCreatedEvent.builder()
                    .doctorId(staffView.getId())
                    .doctorName(staffView.getName())
                    .eSignature(staffView.getESignature())
                    .build());
        }
    }

    @EventHandler
    public void on(StaffInfoUpdatedEvent event) {
        log.info("Handling StaffInfoUpdatedEvent for staff ID: {}", event.staffId());
        repository.findById(event.staffId())
                .ifPresent(staffView -> {
                    staffView.handleUpdate(event);
                    repository.save(staffView);

                    if (staffView.getRole()
                            .equals(Role.DOCTOR)) {
                        eventGateway.publish(DoctorUpdatedEvent.builder()
                                .doctorId(staffView.getId())
                                .doctorName(staffView.getName())
                                .eSignature(staffView.getESignature())
                                .build());
                    }
                });


    }

    @EventHandler
    public void on(DayOffRequestedEvent event) {
        log.info("Handling DayOffRequestedEvent for staff ID: {}", event.staffId());
        repository.findById(event.staffId())
                .ifPresent(staffView -> {
                    staffView.handleDayOffsRequest(event.dayOffs());
                    repository.save(staffView);
                });
    }

    @EventHandler
    public void on(StaffDeletedEvent event) {
        log.info("Handling StaffDeletedEvent for staff ID: {}", event.staffId());
        repository.findById(event.staffId())
                .ifPresent(staffView -> {
                    staffView.handleDelete();
                    repository.save(staffView);

                    if (staffView.getRole()
                            .equals(Role.DOCTOR)) {
                        eventGateway.publish(DoctorDeletedEvent.builder()
                                .doctorId(staffView.getId())

                                .build());
                    }
                });
    }
}