package com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projector;


import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.booking.contract.event.MedicalServiceCreatedEvent;
import com.clinic.c46.booking.contract.event.MedicalServiceDeletedEvent;
import com.clinic.c46.booking.contract.event.MedicalServiceInfoUpdatedEvent;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.ServiceRepView;
import com.clinic.c46.clinical.workflow.application.port.out.ServiceRepViewRepository;
import lombok.RequiredArgsConstructor;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ProcessingGroup("com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.projector")
public class ServiceRepViewProjector {
    private final ServiceRepViewRepository serviceRepViewRepository;

    @EventHandler
    public void handle(MedicalServiceCreatedEvent event) {
        if (serviceRepViewRepository.existsById(event.medicalServiceId())) {
            return;
        }

        ServiceRepView serviceRepView = ServiceRepView.builder()
                .id(event.medicalServiceId())
                .name(event.name())
                .departmentId(event.departmentId())
                .processingPriority(event.processingPriority())
                .formTemplate(event.formTemplate())
                .build();
        serviceRepView.markCreated();
        serviceRepViewRepository.save(serviceRepView);
    }

    @EventHandler
    public void handle(MedicalServiceInfoUpdatedEvent event) {
        // Find resource -> throw runtime error for axon retry
        ServiceRepView serviceRepView = serviceRepViewRepository.findById(event.medicalServiceId())
                .orElseThrow(() -> new RuntimeException(
                        "[exam-flow.projection.medical-service.update.not-found] [service-id: ]" + event.medicalServiceId()));

        // Update data
        serviceRepView.setName(event.name());
        serviceRepView.setDepartmentId(event.departmentId());
        serviceRepView.setProcessingPriority(event.processingPriority());
        serviceRepView.setFormTemplate(event.formTemplate());
        serviceRepView.markUpdated();

        // Save
        serviceRepViewRepository.save(serviceRepView);

    }

    @EventHandler
    public void handle(MedicalServiceDeletedEvent event) {
        serviceRepViewRepository.findById(event.medicalServiceId())
                .ifPresent(serviceRepViewRepository::delete);
    }

}
