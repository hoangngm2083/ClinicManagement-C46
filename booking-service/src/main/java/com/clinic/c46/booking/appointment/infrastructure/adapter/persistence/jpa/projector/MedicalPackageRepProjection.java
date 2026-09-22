package com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projector;

import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.booking.appointment.application.port.out.MedicalPackageRepViewRepository;
import com.clinic.c46.booking.appointment.application.port.out.ServiceRepViewRepository;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.MedicalPackageRepView;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.ServiceRepView;
import com.clinic.c46.booking.contract.dto.MedicalPackagePrice;
import com.clinic.c46.booking.contract.event.MedicalPackageCreatedEvent;
import com.clinic.c46.booking.contract.event.MedicalPackageDeletedEvent;
import com.clinic.c46.booking.contract.event.MedicalPackageInfoUpdatedEvent;
import com.clinic.c46.booking.contract.event.MedicalPackagePriceUpdatedEvent;
import com.clinic.c46.platform.starter.exception.TransientDataNotReadyException;
import lombok.RequiredArgsConstructor;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
@ProcessingGroup("com.clinic.c46.booking.appointment.application.listener")
public class MedicalPackageRepProjection {

    private final MedicalPackageRepViewRepository medicalPackageRepository;
    private final ServiceRepViewRepository serviceRepViewRepository;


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
    public void on(MedicalPackageCreatedEvent event) {
        // Check eventual consistency - ensure all required services exist
        Set<ServiceRepView> services = new HashSet<>(serviceRepViewRepository.findAllById(event.serviceIds()));
        if (services.size() != event.serviceIds().size()) {
            throw new TransientDataNotReadyException(
                "Not all medical services are ready for package creation. Expected: " + event.serviceIds().size() +
                ", Found: " + services.size()
            );
        }

        Set<MedicalPackagePrice> prices = new HashSet<>();
        prices.add(new MedicalPackagePrice(event.priceVersion(), event.price()));

        MedicalPackageRepView view = MedicalPackageRepView.builder()
                .medicalPackageId(event.medicalPackageId())
                .medicalPackageName(event.name())
                .prices(prices)
                .currentPriceVersion(event.priceVersion())
                .services(services)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        medicalPackageRepository.save(view);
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
    public void on(MedicalPackagePriceUpdatedEvent event) {
        medicalPackageRepository.findById(event.medicalPackageId())
                .ifPresent(view -> {
                    Set<MedicalPackagePrice> prices = view.getPrices();
                    if (prices == null) {
                        prices = new HashSet<>();
                    }
                    // Remove existing price with same version if exists
                    prices.removeIf(price -> price.getVersion() == event.newPriceVersion());
                    // Add new price
                    prices.add(new MedicalPackagePrice(event.newPriceVersion(), event.newPrice()));
                    view.setPrices(prices);
                    view.setCurrentPriceVersion(event.newPriceVersion());
                    view.setUpdatedAt(LocalDateTime.now());
                    medicalPackageRepository.save(view);
                });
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
    public void on(MedicalPackageInfoUpdatedEvent event) {
        medicalPackageRepository.findById(event.medicalPackageId())
                .ifPresent(view -> {
                    view.setMedicalPackageName(event.name());

                    // Check eventual consistency for service updates
                    if (event.serviceIds() != null && !event.serviceIds().isEmpty()) {
                        Set<ServiceRepView> services = new HashSet<>(serviceRepViewRepository.findAllById(event.serviceIds()));
                        if (services.size() != event.serviceIds().size()) {
                            throw new TransientDataNotReadyException(
                                "Not all medical services are ready for package update. Expected: " + event.serviceIds().size() +
                                ", Found: " + services.size()
                            );
                        }
                        view.setServices(services);
                    }

                    view.setUpdatedAt(LocalDateTime.now());
                    medicalPackageRepository.save(view);
                });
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
    public void on(MedicalPackageDeletedEvent event) {
        medicalPackageRepository.findById(event.medicalPackageId())
                .ifPresent(view -> {
                    view.setDeletedAt(LocalDateTime.now());
                    medicalPackageRepository.save(view);
                });
    }

}
