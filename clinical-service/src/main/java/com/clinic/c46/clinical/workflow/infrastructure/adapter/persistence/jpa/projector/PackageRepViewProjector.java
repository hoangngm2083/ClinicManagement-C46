package com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projector;


import com.clinic.c46.clinical.workflow.application.port.out.MedicalFormViewRepository;
import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.booking.contract.dto.MedicalPackagePrice;
import com.clinic.c46.booking.contract.event.MedicalPackageCreatedEvent;
import com.clinic.c46.booking.contract.event.MedicalPackageDeletedEvent;
import com.clinic.c46.booking.contract.event.MedicalPackageInfoUpdatedEvent;
import com.clinic.c46.booking.contract.event.MedicalPackagePriceUpdatedEvent;
import com.clinic.c46.platform.starter.exception.TransientDataNotReadyException;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.PackageRepView;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.ServiceRepView;
import com.clinic.c46.clinical.workflow.application.port.out.PackageRepViewRepository;
import com.clinic.c46.clinical.workflow.application.port.out.ServiceRepViewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
@ProcessingGroup("com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.projector")
public class PackageRepViewProjector {
    private final PackageRepViewRepository packageRepViewRepository;
    private final ServiceRepViewRepository serviceRepViewRepository;
    private final MedicalFormViewRepository medicalFormViewRepository;

    @EventHandler
    @Retryable(
        retryFor = {Exception.class},
        maxAttemptsExpression = "#{${retry.maxAttempts}}",
        backoff = @Backoff(
            delayExpression = "#{${retry.maxDelay}/3}",
            maxDelayExpression = "#{${retry.maxDelay}}",
            multiplier = 2.0
        )
    )
    public void handle(MedicalPackageCreatedEvent event) {
        if (packageRepViewRepository.existsById(event.medicalPackageId())) {
            log.info("[exam-flow.projection.medical-package.create.existed] [package-id: {}]",
                    event.medicalPackageId());
            return;
        }

        Set<ServiceRepView> serviceRepViews = handleGetServicesByIds(event.serviceIds());

        Set<MedicalPackagePrice> prices = new HashSet<>();
        prices.add(new MedicalPackagePrice(event.priceVersion(), event.price()));

        PackageRepView packageRepView = PackageRepView.builder()
                .id(event.medicalPackageId())
                .prices(prices)
                .currentPriceVersion(event.priceVersion())
                .services(serviceRepViews)
                .build();

        packageRepView.markCreated();
        packageRepViewRepository.save(packageRepView);
    }


    @EventHandler
    @Retryable(
        retryFor = {Exception.class},
        maxAttemptsExpression = "#{${retry.maxAttempts}}",
        backoff = @Backoff(
            delayExpression = "#{${retry.maxDelay}/3}",
            maxDelayExpression = "#{${retry.maxDelay}}",
            multiplier = 2.0
        )
    )
    public void handle(MedicalPackageInfoUpdatedEvent event) {
        // Find resource -> throw runtime error for axon retry
        PackageRepView packageRepView = handleGetPackageById(event.medicalPackageId());

        Set<ServiceRepView> serviceRepViews = handleGetServicesByIds(event.serviceIds());

        // Update data
        packageRepView.setServices(serviceRepViews);
        packageRepView.markUpdated();
        // Save
        packageRepViewRepository.save(packageRepView);

    }

    @EventHandler
    @Retryable(
        retryFor = {Exception.class},
        maxAttemptsExpression = "#{${retry.maxAttempts}}",
        backoff = @Backoff(
            delayExpression = "#{${retry.maxDelay}/3}",
            maxDelayExpression = "#{${retry.maxDelay}}",
            multiplier = 2.0
        )
    )
    public void handle(MedicalPackagePriceUpdatedEvent event) {
        // Find resource -> throw runtime error for axon retry
        PackageRepView packageRepView = handleGetPackageById(event.medicalPackageId());
        // Update data
        Set<MedicalPackagePrice> prices = packageRepView.getPrices();
        if (prices == null) {
            prices = new HashSet<>();
        }
        // Remove existing price with same version if exists
        prices.removeIf(price -> price.getVersion() == event.newPriceVersion());
        // Add new price
        prices.add(new MedicalPackagePrice(event.newPriceVersion(), event.newPrice()));
        packageRepView.setPrices(prices);
        packageRepView.setCurrentPriceVersion(event.newPriceVersion());
        packageRepView.markUpdated();
        // Save
        packageRepViewRepository.save(packageRepView);

    }

    @EventHandler
    @Retryable(
        retryFor = {Exception.class},
        maxAttemptsExpression = "#{${retry.maxAttempts}}",
        backoff = @Backoff(
            delayExpression = "#{${retry.maxDelay}/3}",
            maxDelayExpression = "#{${retry.maxDelay}}",
            multiplier = 2.0
        )
    )
    public void handle(MedicalPackageDeletedEvent event) {
        packageRepViewRepository.findById(event.medicalPackageId())
                .ifPresent(this::remove);
    }

    private void remove(PackageRepView medicalPackage) {
        if (medicalFormViewRepository.existsByPackageId(medicalPackage.getId())) {
            medicalPackage.markDeleted();
            packageRepViewRepository.save(medicalPackage);
            return;
        }
        packageRepViewRepository.delete(medicalPackage);
    }


    private PackageRepView handleGetPackageById(String medicalPackageId) {
        return packageRepViewRepository.findById(medicalPackageId)
                .orElseThrow(() -> new TransientDataNotReadyException(
                        "Medical package not ready for update operation. Package ID: " + medicalPackageId));

    }

    private Set<ServiceRepView> handleGetServicesByIds(Set<String> serviceIds) {
        Set<ServiceRepView> serviceRepViews = new HashSet<>(serviceRepViewRepository.findAllById(serviceIds));

        if (serviceRepViews.size() != serviceIds.size()) {
            handleMissingServices(serviceRepViews, serviceIds);
        }

        return serviceRepViews;

    }

    private void handleMissingServices(Set<ServiceRepView> foundServices, Set<String> requiredServiceIds) {
        Set<String> foundIds = foundServices.stream()
                .map(ServiceRepView::getId)
                .collect(Collectors.toSet());

        Set<String> missingIds = requiredServiceIds.stream()
                .filter(id -> !foundIds.contains(id))
                .collect(Collectors.toSet());

        log.warn("[exam-flow.projection.medical-package.create.medical-service.not-found] [missing-services: {}]",
                missingIds);
        throw new TransientDataNotReadyException(
                "Not all medical services are ready for package operation. Missing services: " + missingIds);
    }

}
