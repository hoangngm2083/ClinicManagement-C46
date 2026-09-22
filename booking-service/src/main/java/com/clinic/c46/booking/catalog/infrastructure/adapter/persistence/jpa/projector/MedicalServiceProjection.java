package com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projector;

import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.booking.contract.event.MedicalServiceCreatedEvent;
import com.clinic.c46.booking.contract.event.MedicalServiceDeletedEvent;
import com.clinic.c46.booking.contract.event.MedicalServiceInfoUpdatedEvent;
import com.clinic.c46.platform.starter.exception.TransientDataNotReadyException;
import com.clinic.c46.booking.catalog.application.port.out.DepartmentViewRepRepository;
import com.clinic.c46.booking.catalog.application.port.out.MedicalServiceViewRepository;
import com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projection.DepartmentViewRep;
import com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projection.MedicalServiceView;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
@ProcessingGroup("com.clinic.c46.booking.catalog.application.listener")
public class MedicalServiceProjection {

    private final MedicalServiceViewRepository medicalServiceViewRepository;
    private final DepartmentViewRepRepository departmentViewRepository;

    // Create service
    @EventHandler
    @Transactional
    public void on(MedicalServiceCreatedEvent ev) {
        // idempotency: skip if exists
        if (medicalServiceViewRepository.existsById(ev.medicalServiceId())) return;

        DepartmentViewRep dep = ev.departmentId() != null ? departmentViewRepository.findById(ev.departmentId())
                .orElse(null) : null;


        if (dep == null) {
            throw new TransientDataNotReadyException("Department not found yet for departmentId=" + ev.departmentId());
        }

        MedicalServiceView svc = MedicalServiceView.builder()
                .id(ev.medicalServiceId())
                .name(ev.name())
                .description(ev.description())
                .departmentId(ev.departmentId())
                .departmentName(dep.getName())
                .processingPriority(ev.processingPriority())
                .formTemplate(ev.formTemplate())
                .build();

        svc.markCreated();
        medicalServiceViewRepository.save(svc);
    }

    @EventHandler
    public void on(MedicalServiceInfoUpdatedEvent event) {
        log.debug("Handling MedicalServiceInfoUpdatedEvent for id={}", event.medicalServiceId());


        medicalServiceViewRepository.findById(event.medicalServiceId())
                .ifPresent(view -> {
                    if (event.name() != null) view.setName(event.name());
                    if (event.description() != null) view.setDescription(event.description());
                    if (event.formTemplate() != null) view.setFormTemplate(event.formTemplate());
                    view.setProcessingPriority(event.processingPriority());
                    if (event.departmentId() != null && !event.departmentId()
                            .equals(view.getDepartmentId())) {

                        Optional<DepartmentViewRep> depOpt = departmentViewRepository.findById(event.departmentId());
                        if (depOpt.isEmpty()) {
                            throw new TransientDataNotReadyException(
                                    "[MedicalServiceInfoUpdatedEvent] [DepartmentNotFound] [departmentId=" + event.departmentId() + "]");
                        }
                        DepartmentViewRep dep = depOpt.get();

                        view.setDepartmentName(dep.getName());
                    }

                    view.markUpdated();
                    medicalServiceViewRepository.save(view);
                });
    }

    @EventHandler
    @Transactional
    public void on(MedicalServiceDeletedEvent event) {
        log.debug("Handling MedicalServiceDeletedEvent for id={}", event.medicalServiceId());

        medicalServiceViewRepository.findById(event.medicalServiceId())
                .ifPresent(view -> {
                    view.markDeleted();
                    medicalServiceViewRepository.save(view);
                });
    }
}
