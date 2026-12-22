package com.clinic.c46.clinical.patient.infrastructure.adapter.persistence.jpa.projector;

import com.clinic.c46.clinical.contract.event.PatientCreatedEvent;
import com.clinic.c46.clinical.contract.event.PatientDeletedEvent;
import com.clinic.c46.clinical.contract.patient.PatientIdentityKey;
import com.clinic.c46.clinical.patient.application.port.out.PatientIdentityRepository;
import com.clinic.c46.clinical.patient.application.port.out.PatientViewRepository;
import com.clinic.c46.clinical.patient.domain.event.PatientContactUpdatedEvent;
import com.clinic.c46.clinical.patient.infrastructure.adapter.persistence.jpa.projection.PatientView;
import lombok.RequiredArgsConstructor;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ProcessingGroup("com.clinic.c46.clinical.patient.infrastructure.adapter.persistence.projector")
public class PatientProjection {

    private final PatientViewRepository repository;
    private final PatientIdentityRepository identities;

    @EventHandler
    public void on(PatientCreatedEvent event) {
        PatientView view = PatientView.builder()
                .id(event.patientId())
                .name(event.name())
                .email(event.email())
                .phone(event.phone())
                .build();
        view.markCreated();
        repository.save(view);
        // Also covers patients stored before identities existed, when this projection is built from history.
        PatientIdentityKey.of(event.name(), event.phone())
                .ifPresent(key -> identities.claim(key, event.patientId()));
    }

    @EventHandler
    public void on(PatientContactUpdatedEvent event) {
        repository.findById(event.patientId())
                .ifPresent(view -> {
                    view.setEmail(event.email());
                    view.markUpdated();
                    repository.save(view);
                });
    }

    @EventHandler
    public void on(PatientDeletedEvent event) {
        repository.findById(event.patientId())
                .ifPresent(view -> {
                    view.markDeleted();
                    repository.save(view);
                });
    }
}
