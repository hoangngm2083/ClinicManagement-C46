package com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.jpa.projector;

import com.clinic.c46.clinical.examination.application.port.out.ExamViewRepository;
import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.organization.contract.event.DoctorCreatedEvent;
import com.clinic.c46.organization.contract.event.DoctorDeletedEvent;
import com.clinic.c46.organization.contract.event.DoctorUpdatedEvent;
import com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.jpa.projection.DoctorRepView;
import com.clinic.c46.clinical.examination.application.port.out.DoctorRepViewRepository;
import lombok.RequiredArgsConstructor;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@ProcessingGroup("com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.projector")
public class DoctorRepProjector {

    private final DoctorRepViewRepository repository;
    private final ExamViewRepository examViews;

    @EventHandler
    public void on(DoctorCreatedEvent event) {

        if (repository.existsById(event.doctorId())) return;


        DoctorRepView view = DoctorRepView.builder()
                .id(event.doctorId())
                .name(event.doctorName())
                .eSignature(event.eSignature())
                .build();
        view.markCreated();

        repository.save(view);
    }

    @EventHandler
    public void on(DoctorUpdatedEvent event) {
        Optional<DoctorRepView> existingView = repository.findById(event.doctorId());

        if (existingView.isEmpty()) {
            DoctorRepView newView = DoctorRepView.builder()
                    .id(event.doctorId())
                    .name(event.doctorName())
                    .eSignature(event.eSignature())
                    .build();

            newView.markCreated();
            repository.save(newView);
            return;
        }

        DoctorRepView view = existingView.get();
        view.setName(event.doctorName());
        view.setESignature(event.eSignature());
        view.markUpdated();
        repository.save(view);
    }

    @EventHandler
    public void on(DoctorDeletedEvent event) {
        repository.findById(event.doctorId())
                .ifPresent(this::remove);
    }

    private void remove(DoctorRepView doctor) {
        if (examViews.existsByResultsDoctorId(doctor.getId())) {
            doctor.markDeleted();
            repository.save(doctor);
            return;
        }
        repository.delete(doctor);
    }
}
