package com.clinic.c46.booking.catalog.application.service;

import com.clinic.c46.booking.catalog.application.dto.PackageSummary;
import com.clinic.c46.booking.catalog.application.port.out.MedicalPackageViewRepository;
import com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projection.MedicalPackageView;
import com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projection.MedicalServiceView;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PackageLookupImplTest {

    @Test
    @DisplayName("A package is summarised without its deleted services")
    void leavesDeletedServicesOut() {
        MedicalServiceView live = MedicalServiceView.builder().id("s1").name("Live").build();
        MedicalServiceView deleted = MedicalServiceView.builder().id("s2").name("Deleted").build();
        deleted.markDeleted();
        MedicalPackageViewRepository packages = mock(MedicalPackageViewRepository.class);
        when(packages.findById("p1")).thenReturn(Optional.of(MedicalPackageView.builder()
                .id("p1")
                .medicalServices(Set.of(live, deleted))
                .build()));

        PackageSummary summary = new PackageLookupImpl(packages).find("p1").orElseThrow();

        assertThat(summary.services()).extracting(PackageSummary.Service::id).containsExactly("s1");
    }
}
