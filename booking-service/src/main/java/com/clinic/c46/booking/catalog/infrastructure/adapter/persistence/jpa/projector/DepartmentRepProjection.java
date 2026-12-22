package com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projector;

import com.clinic.c46.booking.catalog.application.port.out.MedicalServiceViewRepository;
import com.clinic.c46.organization.contract.event.DepartmentDeletedEvent;
import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.organization.contract.event.DepartmentCreatedEvent;
import com.clinic.c46.organization.contract.event.DepartmentUpdatedEvent;
import com.clinic.c46.booking.catalog.application.port.out.DepartmentViewRepRepository;
import com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projection.DepartmentViewRep;
import lombok.RequiredArgsConstructor;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@ProcessingGroup("com.clinic.c46.booking.catalog.application.listener")
public class DepartmentRepProjection {
    private final DepartmentViewRepRepository departmentRepo;
    private final MedicalServiceViewRepository services;


    @EventHandler
    @Transactional
    public void on(DepartmentCreatedEvent ev) {

        departmentRepo.save(DepartmentViewRep.builder()
                .id(ev.departmentId())
                .name(ev.departmentName())
                .build());
    }

    @EventHandler
    @Transactional
    public void on(DepartmentUpdatedEvent ev) {
        DepartmentViewRep dep = departmentRepo.findById(ev.departmentId())
                .map(existing -> {
                    existing.setName(ev.name());
                    return existing;
                })
                .orElse(DepartmentViewRep.builder()
                        .id(ev.departmentId())
                        .name(ev.name())
                        .build());
        departmentRepo.save(dep);
    }

    @EventHandler
    @Transactional
    public void on(DepartmentDeletedEvent ev) {
        departmentRepo.findById(ev.departmentId())
                .ifPresent(this::remove);
    }

    private void remove(DepartmentViewRep department) {
        // A deleted service no longer counts as using the department.
        if (services.existsByDepartmentIdAndDeletedAtIsNull(department.getId())) {
            department.markDeleted();
            departmentRepo.save(department);
            return;
        }
        departmentRepo.delete(department);
    }
}
