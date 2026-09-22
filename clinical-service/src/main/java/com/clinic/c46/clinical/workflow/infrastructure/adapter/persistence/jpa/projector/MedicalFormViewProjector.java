package com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projector;


import org.axonframework.config.ProcessingGroup;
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

    @EventHandler
    public void on(MedicalFormCreatedEvent event) {
        if (medicalFormViewRepository.existsById(event.medicalFormId())) return;

        MedicalFormView medicalFormView = MedicalFormView.builder()
                .id(event.medicalFormId())
                .examinationId(event.examinationId())
                .packageIds(event.packageIds())
                .patientId(event.patientId())
                .invoiceId(event.invoiceId())
                .medicalFormStatus(event.status())
                .build();
        medicalFormView.markCreated();
        medicalFormViewRepository.save(medicalFormView);
    }

}
