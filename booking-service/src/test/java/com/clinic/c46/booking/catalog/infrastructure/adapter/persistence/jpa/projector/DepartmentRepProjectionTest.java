package com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projector;

import com.clinic.c46.booking.catalog.application.port.out.DepartmentViewRepRepository;
import com.clinic.c46.booking.catalog.application.port.out.MedicalServiceViewRepository;
import com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projection.DepartmentViewRep;
import com.clinic.c46.organization.contract.event.DepartmentDeletedEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DepartmentRepProjectionTest {

    @Mock
    private DepartmentViewRepRepository departments;
    @Mock
    private MedicalServiceViewRepository services;

    @InjectMocks
    private DepartmentRepProjection projection;

    @Test
    @DisplayName("A department a live service belongs to is only marked as deleted")
    void marksReferencedDepartment() {
        DepartmentViewRep department = DepartmentViewRep.builder().id("d1").build();
        when(departments.findById("d1")).thenReturn(Optional.of(department));
        when(services.existsByDepartmentIdAndDeletedAtIsNull("d1")).thenReturn(true);

        projection.on(new DepartmentDeletedEvent("d1"));

        assertTrue(department.isDeleted());
        verify(departments).save(department);
    }

    @Test
    @DisplayName("A department without live services is removed")
    void removesUnreferencedDepartment() {
        DepartmentViewRep department = DepartmentViewRep.builder().id("d1").build();
        when(departments.findById("d1")).thenReturn(Optional.of(department));

        projection.on(new DepartmentDeletedEvent("d1"));

        verify(departments).delete(department);
    }
}
