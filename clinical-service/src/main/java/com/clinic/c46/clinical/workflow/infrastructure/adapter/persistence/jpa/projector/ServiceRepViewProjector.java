package com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projector;


import com.clinic.c46.clinical.workflow.application.port.out.QueueItemViewRepository;
import com.clinic.c46.clinical.workflow.application.port.out.MedicalFormViewRepository;
import com.clinic.c46.clinical.workflow.application.port.out.PackageRepViewRepository;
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
    private final PackageRepViewRepository packageRepViewRepository;
    private final MedicalFormViewRepository medicalFormViewRepository;
    private final QueueItemViewRepository queueItemViewRepository;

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
                .ifPresent(this::remove);
    }

    // A row still referenced here is only marked: open forms must keep accepting results for it.
    private void remove(ServiceRepView service) {
        if (isInUse(service.getId())) {
            service.markDeleted();
            serviceRepViewRepository.save(service);
            return;
        }
        serviceRepViewRepository.delete(service);
    }

    private boolean isInUse(String serviceId) {
        return medicalFormViewRepository.existsByServiceIdsContaining(serviceId)
                || packageRepViewRepository.existsByServicesId(serviceId)
                || queueItemViewRepository.existsByServiceId(serviceId);
    }

}
