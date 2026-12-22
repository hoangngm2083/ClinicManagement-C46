package com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projector;

import com.clinic.c46.clinical.workflow.application.port.out.MedicalFormViewRepository;
import com.clinic.c46.clinical.workflow.application.port.out.PackageRepViewRepository;
import com.clinic.c46.clinical.workflow.domain.event.MedicalFormCompletedEvent;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.MedicalFormView;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MedicalFormViewProjectorTest {

    @Mock
    private MedicalFormViewRepository forms;
    @Mock
    private PackageRepViewRepository packages;

    @InjectMocks
    private MedicalFormViewProjector projector;

    @Test
    @DisplayName("A completed medical form shows the completed status")
    void marksCompletedForm() {
        MedicalFormView form = MedicalFormView.builder().id("f1").medicalFormStatus("CREATED").build();
        when(forms.findById("f1")).thenReturn(Optional.of(form));

        projector.on(new MedicalFormCompletedEvent("f1", "COMPLETED"));

        assertEquals("COMPLETED", form.getMedicalFormStatus());
        verify(forms).save(form);
    }
}
