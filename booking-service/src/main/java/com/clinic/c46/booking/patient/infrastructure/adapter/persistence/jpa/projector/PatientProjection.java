package com.clinic.c46.booking.patient.infrastructure.adapter.persistence.jpa.projector;


import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.booking.contract.event.PatientCreatedEvent;
import com.clinic.c46.booking.patient.application.port.out.PatientViewRepository;
import com.clinic.c46.booking.patient.domain.event.PatientDeletedEvent;
import com.clinic.c46.booking.patient.infrastructure.adapter.persistence.jpa.projection.PatientView;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
@ProcessingGroup("com.clinic.c46.booking.patient.application.listener")
public class PatientProjection {

    private final PatientViewRepository repository;


    @EventHandler
    public void on(PatientCreatedEvent event) {
        log.debug("Handling PatientCreatedEvent: {}", event);

        PatientView view = PatientView.builder()
                .id(event.patientId())
                .name(event.name())
                .email(event.email())
                .phone(event.phone())
                .build();

        view.create();
        repository.save(view);
    }

    @EventHandler
    public void on(PatientDeletedEvent event) {
        log.debug("Handling PatientDeletedEvent: {}", event);
        repository.findById(event.patientId())
                .ifPresent(view -> {
                    view.delete();
                    repository.save(view);
                });
    }
}
