package com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projector;

import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.booking.appointment.application.port.out.ServiceRepViewRepository;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.ServiceRepView;
import com.clinic.c46.booking.contract.event.MedicalServiceCreatedEvent;
import com.clinic.c46.booking.contract.event.MedicalServiceDeletedEvent;
import com.clinic.c46.booking.contract.event.MedicalServiceInfoUpdatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
@ProcessingGroup("com.clinic.c46.booking.appointment.application.listener")
public class ServiceProjection {

    private final ServiceRepViewRepository serviceRepViewRepository;

    @EventHandler
    @Transactional
    public void on(MedicalServiceCreatedEvent event) {
        // idempotency: skip if exists
        if (serviceRepViewRepository.existsById(event.medicalServiceId())) {
            return;
        }

        ServiceRepView serviceRepView = ServiceRepView.builder()
                .id(event.medicalServiceId())
                .name(event.name())
                .build();

        serviceRepViewRepository.save(serviceRepView);
        log.debug("Created ServiceRepView for service id: {}", event.medicalServiceId());
    }

    @EventHandler
    @Transactional
    public void on(MedicalServiceInfoUpdatedEvent event) {
        log.debug("Handling MedicalServiceInfoUpdatedEvent for id={}", event.medicalServiceId());

        serviceRepViewRepository.findById(event.medicalServiceId())
                .ifPresent(view -> {
                    if (event.name() != null) {
                        view.setName(event.name());
                    }
                    serviceRepViewRepository.save(view);
                });
    }

    @EventHandler
    @Transactional
    public void on(MedicalServiceDeletedEvent event) {
        log.debug("Handling MedicalServiceDeletedEvent for id={}", event.medicalServiceId());
        serviceRepViewRepository.deleteById(event.medicalServiceId());
    }
}

