package com.clinic.c46.organization.staff.infrastructure.adapter.persistence.jpa.projector;


import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.organization.contract.event.DepartmentCreatedEvent;
import com.clinic.c46.organization.staff.application.port.out.DepartmentViewRepository;
import com.clinic.c46.organization.staff.infrastructure.adapter.persistence.jpa.projection.DepartmentView;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@ProcessingGroup("com.clinic.c46.identity.staff.application.listener")
public class DepartmentProjection {

    private final DepartmentViewRepository departmentViewRepository;


    @EventHandler
    @Transactional
    public void on(DepartmentCreatedEvent event) {

        DepartmentView departmentView = new DepartmentView(event.departmentId(), event.departmentName(),
                event.description());
        departmentViewRepository.save(departmentView);

    }

    @EventHandler
    @Transactional
    public void on(com.clinic.c46.organization.contract.event.DepartmentDeletedEvent event) {
        departmentViewRepository.findById(event.departmentId())
                .ifPresent(view -> {
                    view.handleDelete();
                    departmentViewRepository.save(view);
                });
    }
}
