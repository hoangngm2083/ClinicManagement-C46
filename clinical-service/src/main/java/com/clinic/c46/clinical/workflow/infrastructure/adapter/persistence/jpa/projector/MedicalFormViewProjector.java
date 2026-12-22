package com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projector;


import java.util.stream.Collectors;
import java.util.Set;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.ServiceRepView;
import com.clinic.c46.clinical.workflow.application.port.out.PackageRepViewRepository;
import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.clinical.workflow.domain.event.MedicalFormCompletedEvent;
import com.clinic.c46.clinical.workflow.domain.event.MedicalFormCreatedEvent;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.MedicalFormView;
import com.clinic.c46.clinical.workflow.application.port.out.MedicalFormViewRepository;
import lombok.RequiredArgsConstructor;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ProcessingGroup("com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.projector")
public class MedicalFormViewProjector {

    private final MedicalFormViewRepository medicalFormViewRepository;
    private final PackageRepViewRepository packageRepViewRepository;

    @EventHandler
    public void on(MedicalFormCreatedEvent event) {
        if (medicalFormViewRepository.existsById(event.medicalFormId())) return;

        MedicalFormView medicalFormView = MedicalFormView.builder()
                .id(event.medicalFormId())
                .examinationId(event.examinationId())
                .packageIds(event.packageIds())
                .serviceIds(currentServiceIds(event.packageIds()))
                .patientId(event.patientId())
                .invoiceId(event.invoiceId())
                .medicalFormStatus(event.status())
                .build();
        medicalFormView.markCreated();
        medicalFormViewRepository.save(medicalFormView);
    }

    @EventHandler
    public void on(MedicalFormCompletedEvent event) {
        medicalFormViewRepository.findById(event.medicalFormId())
                .ifPresent(form -> {
                    form.setMedicalFormStatus(event.status());
                    form.markUpdated();
                    medicalFormViewRepository.save(form);
                });
    }

    private Set<String> currentServiceIds(Set<String> packageIds) {
        return packageRepViewRepository.findAllById(packageIds)
                .stream()
                .flatMap(medicalPackage -> medicalPackage.getServices().stream())
                .filter(service -> !service.isDeleted())
                .map(ServiceRepView::getId)
                .collect(Collectors.toSet());
    }

}
