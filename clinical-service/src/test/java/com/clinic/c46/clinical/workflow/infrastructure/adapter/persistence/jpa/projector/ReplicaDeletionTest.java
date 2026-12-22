package com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projector;

import com.clinic.c46.booking.contract.event.MedicalPackageDeletedEvent;
import com.clinic.c46.booking.contract.event.MedicalServiceDeletedEvent;
import com.clinic.c46.clinical.workflow.application.port.out.MedicalFormViewRepository;
import com.clinic.c46.clinical.workflow.application.port.out.PackageRepViewRepository;
import com.clinic.c46.clinical.workflow.application.port.out.QueueItemViewRepository;
import com.clinic.c46.clinical.workflow.application.port.out.ServiceRepViewRepository;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.PackageRepView;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.ServiceRepView;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReplicaDeletionTest {

    @Mock
    private ServiceRepViewRepository services;
    @Mock
    private PackageRepViewRepository packages;
    @Mock
    private MedicalFormViewRepository forms;
    @Mock
    private QueueItemViewRepository queueItems;

    @InjectMocks
    private ServiceRepViewProjector serviceProjector;
    @InjectMocks
    private PackageRepViewProjector packageProjector;

    @Test
    @DisplayName("A service an earlier form holds is only marked as deleted")
    void marksReferencedService() {
        ServiceRepView service = ServiceRepView.builder().id("s1").build();
        when(services.findById("s1")).thenReturn(Optional.of(service));
        when(forms.existsByServiceIdsContaining("s1")).thenReturn(true);

        serviceProjector.handle(MedicalServiceDeletedEvent.builder().medicalServiceId("s1").build());

        assertTrue(service.isDeleted());
        verify(services).save(service);
    }

    @Test
    @DisplayName("A service nothing references is removed")
    void removesUnreferencedService() {
        ServiceRepView service = ServiceRepView.builder().id("s1").build();
        when(services.findById("s1")).thenReturn(Optional.of(service));

        serviceProjector.handle(MedicalServiceDeletedEvent.builder().medicalServiceId("s1").build());

        assertFalse(service.isDeleted());
        verify(services).delete(service);
    }

    @Test
    @DisplayName("A package a form was created with is only marked as deleted")
    void marksReferencedPackage() {
        PackageRepView medicalPackage = PackageRepView.builder().id("p1").build();
        when(packages.findById("p1")).thenReturn(Optional.of(medicalPackage));
        when(forms.existsByPackageId("p1")).thenReturn(true);

        packageProjector.handle(MedicalPackageDeletedEvent.builder().medicalPackageId("p1").build());

        assertTrue(medicalPackage.isDeleted());
        verify(packages).save(medicalPackage);
    }

    @Test
    @DisplayName("A package no form uses is removed")
    void removesUnreferencedPackage() {
        PackageRepView medicalPackage = PackageRepView.builder().id("p1").build();
        when(packages.findById("p1")).thenReturn(Optional.of(medicalPackage));

        packageProjector.handle(MedicalPackageDeletedEvent.builder().medicalPackageId("p1").build());

        verify(packages).delete(medicalPackage);
    }
}
