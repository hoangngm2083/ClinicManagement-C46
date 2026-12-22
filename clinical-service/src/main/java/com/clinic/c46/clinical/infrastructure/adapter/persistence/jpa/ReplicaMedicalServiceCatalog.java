package com.clinic.c46.clinical.infrastructure.adapter.persistence.jpa;

import com.clinic.c46.clinical.examination.application.port.out.MedicalServiceCatalog;
import com.clinic.c46.clinical.workflow.application.port.out.ServiceRepViewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

@Component
@RequiredArgsConstructor
public class ReplicaMedicalServiceCatalog implements MedicalServiceCatalog {

    private final ServiceRepViewRepository services;

    @Override
    public CompletableFuture<Boolean> exists(String serviceId) {
        return CompletableFuture.completedFuture(services.existsById(serviceId));
    }
}
