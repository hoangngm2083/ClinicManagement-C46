package com.clinic.c46.clinical.infrastructure.adapter.persistence.jpa;

import com.clinic.c46.clinical.workflow.application.port.out.ServiceRepViewRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReplicaMedicalServiceCatalogTest {

    @Test
    @DisplayName("A service that still has a row, deleted or not, exists for result entry")
    void anyKeptRowExists() {
        ServiceRepViewRepository services = mock(ServiceRepViewRepository.class);
        when(services.existsById("s1")).thenReturn(true);
        ReplicaMedicalServiceCatalog catalog = new ReplicaMedicalServiceCatalog(services);

        assertThat(catalog.exists("s1").join()).isTrue();
        assertThat(catalog.exists("unknown").join()).isFalse();
    }
}
