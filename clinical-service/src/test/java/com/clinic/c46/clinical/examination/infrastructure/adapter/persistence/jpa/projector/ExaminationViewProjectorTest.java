package com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.jpa.projector;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.clinic.c46.clinical.contract.event.ExaminationCreatedEvent;
import com.clinic.c46.clinical.examination.application.port.out.DoctorRepViewRepository;
import com.clinic.c46.clinical.examination.application.port.out.ExamViewRepository;
import com.clinic.c46.clinical.examination.application.port.out.PatientRepRepository;
import com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.jpa.projection.ExamView;
import com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.jpa.projection.PatientRep;
import com.clinic.c46.platform.starter.exception.TransientDataNotReadyException;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ExaminationViewProjectorTest {

    private final ExamViewRepository exams = mock(ExamViewRepository.class);
    private final PatientRepRepository patients = mock(PatientRepRepository.class);
    private final ExaminationViewProjector projector =
            new ExaminationViewProjector(exams, mock(DoctorRepViewRepository.class), patients);

    private static ExaminationCreatedEvent created() {
        return ExaminationCreatedEvent.builder()
                .examinationId("exam-1").patientId("pat-1").medicalFormId("form-1")
                .createdByStaffId("staff-1").build();
    }

    @Test
    @DisplayName("The patient shown on an examination comes from the local replica")
    void takesThePatientFromTheReplica() {
        when(patients.findById("pat-1")).thenReturn(Optional.of(new PatientRep("pat-1", "An", "an@example.com")));

        projector.on(created());

        ArgumentCaptor<ExamView> saved = ArgumentCaptor.forClass(ExamView.class);
        verify(exams).save(saved.capture());
        assertThat(saved.getValue().getPatientName()).isEqualTo("An");
        assertThat(saved.getValue().getPatientEmail()).isEqualTo("an@example.com");
    }

    @Test
    @DisplayName("A patient missing from the replica fails the event instead of saving a nameless examination")
    void failsWhenTheReplicaHasNoPatient() {
        when(patients.findById("pat-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projector.on(created())).isInstanceOf(TransientDataNotReadyException.class);

        verifyNoInteractions(exams);
    }
}
