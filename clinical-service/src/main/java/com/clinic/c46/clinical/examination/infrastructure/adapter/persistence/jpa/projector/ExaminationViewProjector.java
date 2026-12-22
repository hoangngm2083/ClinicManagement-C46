package com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.jpa.projector;

import com.clinic.c46.booking.contract.event.PatientCreatedEvent;
import com.clinic.c46.platform.starter.exception.TransientDataNotReadyException;
import com.clinic.c46.clinical.examination.application.port.out.PatientRepRepository;
import com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.jpa.projection.PatientRep;
import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.clinical.contract.event.ExaminationCompletedEvent;
import com.clinic.c46.clinical.contract.event.ExaminationCreatedEvent;
import com.clinic.c46.clinical.contract.event.ResultAddedEvent;
import com.clinic.c46.platform.starter.exception.ResourceNotFoundException;
import com.clinic.c46.clinical.examination.domain.event.ExaminationDeletedEvent;
import com.clinic.c46.clinical.examination.domain.event.ResultRemovedEvent;
import com.clinic.c46.clinical.examination.domain.event.ResultStatusUpdatedEvent;
import com.clinic.c46.clinical.examination.domain.valueObject.ExaminationStatus;
import com.clinic.c46.clinical.examination.domain.valueObject.ResultStatus;
import com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.jpa.projection.DoctorRepView;
import com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.jpa.projection.ExamView;
import com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.jpa.projection.ResultView;
import com.clinic.c46.clinical.examination.application.port.out.DoctorRepViewRepository;
import com.clinic.c46.clinical.examination.application.port.out.ExamViewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
@ProcessingGroup("com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.projector")
public class ExaminationViewProjector {

    private final ExamViewRepository examViewRepository;
    private final DoctorRepViewRepository doctorViewRepository;
    private final PatientRepRepository patientRepRepository;

    // Same processing group as the handler below, so a rebuild always sees the patient first.
    @EventHandler
    public void on(PatientCreatedEvent event) {
        patientRepRepository.save(new PatientRep(event.patientId(), event.name(), event.email()));
    }

    @EventHandler
    public void on(ExaminationCreatedEvent event) {
        log.info("[examination.projection.ExaminationCreatedEvent]: {}", event.examinationId());
        ExamView view = ExamView.builder()
                .id(event.examinationId())
                .patientId(event.patientId())
                .medicalFormId(event.medicalFormId())
                .createdByStaffId(event.createdByStaffId())
                .status(ExaminationStatus.PENDING)
                .build();

        PatientRep patient = patientRepRepository.findById(event.patientId())
                .orElseThrow(() -> new TransientDataNotReadyException(
                        "[examination.projection.ExaminationCreatedEvent.patient-not-found] patientId: "
                                + event.patientId()));

        view.setPatientName(patient.getName());
        view.setPatientEmail(patient.getEmail());
        view.markCreated();
        examViewRepository.save(view);
    }

    @EventHandler
    public void on(ResultAddedEvent event) {
        log.info("[examination.projection.ResultAddedEvent] {}", event.serviceId());
        examViewRepository.findById(event.examinationId())
                .filter(view -> !view.containsServiceId(event.serviceId()))
                .ifPresent(view -> addResultToView(view, event));
    }

    private void addResultToView(ExamView view, ResultAddedEvent event) {
        DoctorRepView doctorRepView = getDoctorOrThrow(event.doctorId());
        ResultView resultView = buildResultView(event, doctorRepView.getName());
        resultView.markCreated();
        view.addResultView(resultView);
        view.markUpdated();
        examViewRepository.save(view);
    }

    private DoctorRepView getDoctorOrThrow(String doctorId) {
        return doctorViewRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Bác sĩ (" + doctorId + ")"));
    }

    private ResultView buildResultView(ResultAddedEvent event, String doctorName) {
        return ResultView.builder()
                .serviceId(event.serviceId())
                .doctorId(event.doctorId())
                .data(event.data())
                .pdfUrl(null)
                .status(ResultStatus.CREATED)
                .doctorName(doctorName)
                .build();
    }

    @EventHandler
    public void on(ResultRemovedEvent event) {
        log.info("[examination.projection.ResultRemovedEvent] {}", event.toString());

        examViewRepository.findById(event.examId())
                .ifPresent(view -> {
                    view.removeResultView(event.serviceId());
                    view.markUpdated();
                    examViewRepository.save(view);
                });
    }

    @EventHandler
    public void on(ResultStatusUpdatedEvent event) {
        log.debug("[examination.projection.ResultStatusUpdatedEvent] {}", event.examId());
        examViewRepository.findById(event.examId())
                .ifPresent(view -> {
                    view.getResults()
                            .stream()
                            .filter(r -> r.getServiceId()
                                    .equals(event.serviceId()))
                            .findFirst()
                            .ifPresent(resultView -> {
                                resultView.setStatus(event.newStatus());
                                view.markUpdated();
                                examViewRepository.save(view);
                            });
                });
    }

    @EventHandler
    public void on(ExaminationDeletedEvent event) {
        log.debug("Handling ExaminationDeletedEvent: {}", event.examId());
        examViewRepository.findById(event.examId())
                .ifPresent(view -> {
                    view.markDeleted();
                    examViewRepository.save(view);
                });
    }

    @EventHandler
    public void on(ExaminationCompletedEvent event) {
        log.info("Handling ExaminationCompletedEvent: {}", event.examinationId());
        examViewRepository.findById(event.examinationId())
                .ifPresent(view -> {
                    view.setStatus(ExaminationStatus.valueOf(event.status()));
                    view.markUpdated();
                    examViewRepository.save(view);
                });
    }
}
