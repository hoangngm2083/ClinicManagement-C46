package com.clinic.c46.clinical.workflow.application.service;

import com.clinic.c46.clinical.workflow.application.port.out.PackageRepViewRepository;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.PackageRepView;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.ServiceRepView;
import com.clinic.c46.platform.starter.helper.SpecificationBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PackageViewReaderTest {

    @Test
    @DisplayName("A package is read without its deleted services")
    void leavesDeletedServicesOut() {
        ServiceRepView live = ServiceRepView.builder().id("s1").build();
        ServiceRepView deleted = ServiceRepView.builder().id("s2").build();
        deleted.markDeleted();
        PackageRepViewRepository packages = mock(PackageRepViewRepository.class);
        ServiceMapper mapper = mock(ServiceMapper.class);
        when(packages.findAll(ArgumentMatchers.<Specification<PackageRepView>>any()))
                .thenReturn(List.of(PackageRepView.builder().id("p1").services(Set.of(live, deleted)).build()));

        var result = new PackageViewReader(packages, mapper,
                mock(SpecificationBuilder.class, RETURNS_DEEP_STUBS)).findActiveByIds(Set.of("p1"));

        assertThat(result).hasSize(1);
        verify(mapper).toDto(live);
        verify(mapper, never()).toDto(deleted);
    }
}
