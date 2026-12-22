package com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa;

import com.clinic.c46.booking.catalog.application.port.out.DepartmentViewRepRepository;
import com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projection.DepartmentViewRep;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReplicaDepartmentDirectoryTest {

    @Test
    @DisplayName("A deleted department is not reported as existing")
    void leavesDeletedDepartmentsOut() {
        DepartmentViewRep live = DepartmentViewRep.builder().id("d1").build();
        DepartmentViewRep deleted = DepartmentViewRep.builder().id("d2").build();
        deleted.markDeleted();
        DepartmentViewRepRepository departments = mock(DepartmentViewRepRepository.class);
        when(departments.findAllById(Set.of("d1", "d2"))).thenReturn(List.of(live, deleted));

        assertThat(new ReplicaDepartmentDirectory(departments).existingIds(Set.of("d1", "d2")))
                .containsExactly("d1");
    }
}
