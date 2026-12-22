package com.clinic.c46.booking.billing.infrastructure.adapter.persistence.jpa.projector;


import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.booking.contract.event.InvoiceCreatedEvent;
import com.clinic.c46.booking.billing.domain.aggregate.InvoiceStatus;
import com.clinic.c46.booking.contract.event.InvoicePaidEvent;
import com.clinic.c46.booking.billing.domain.event.PaymentInitiatedEvent;
import com.clinic.c46.booking.billing.domain.event.PaymentReleasedEvent;
import com.clinic.c46.booking.billing.infrastructure.adapter.persistence.jpa.projection.InvoiceProjection;
import com.clinic.c46.booking.billing.infrastructure.adapter.persistence.jpa.projection.MedicalPackageRep;
import com.clinic.c46.booking.billing.application.port.out.InvoiceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Builds the invoice read model from the event alone.
 *
 * <p>Handlers here MUST stay synchronous: saving on another thread lets Axon commit the token before the row
 * is written, and a crash in between loses the invoice for good.
 */
@Component
@RequiredArgsConstructor
@Slf4j
@ProcessingGroup("com.clinic.c46.booking.billing.infrastructure.adapter.persistence.projector")
public class InvoiceProjector {

    private final InvoiceRepository invoiceRepository;

    @EventHandler
    public void on(InvoiceCreatedEvent event) {
        // Events stored before the snapshot was added carry no patient: keep the row that is there, and without
        // one dead-letter the event instead of writing an invoice that belongs to nobody.
        if (event.patientId() == null) {
            if (invoiceRepository.existsById(event.invoiceId())) {
                return;
            }
            throw new IllegalStateException("InvoiceCreatedEvent without a patient: " + event.invoiceId());
        }
        Set<MedicalPackageRep> packages = Optional.ofNullable(event.packages()).orElse(List.of()).stream()
                .map(p -> new MedicalPackageRep(p.id(), p.name(), p.price(), p.priceVersion()))
                .collect(Collectors.toSet());

        BigDecimal totalAmount = hasValidSnapshotPrice(event)
                // Price agreed at booking time - unaffected by later package price changes.
                ? event.snapshotPrice()
                : packages.stream()
                        .map(MedicalPackageRep::price)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

        InvoiceProjection projection = InvoiceProjection.builder()
                .id(event.invoiceId())
                .patientId(event.patientId())
                .totalAmount(totalAmount)
                .medicalPackages(packages)
                .status(InvoiceStatus.PENDING_PAYMENT)
                .build();
        projection.markCreated();

        invoiceRepository.save(projection);
        log.info("[InvoiceProjector] Created invoice view {} (totalAmount={})",
                event.invoiceId(), totalAmount);
    }

    @EventHandler
    public void on(InvoicePaidEvent event) {
        updateStatus(event.getInvoiceId(), InvoiceStatus.PAYED);
    }

    /** Invoice locked to a transaction - the read model must reflect it so the UI blocks a re-click. */
    @EventHandler
    public void on(PaymentInitiatedEvent event) {
        updateStatus(event.invoiceId(), InvoiceStatus.PAYMENT_IN_PROGRESS);
    }

    /** Transaction failed -> reopen the invoice for another payment attempt. */
    @EventHandler
    public void on(PaymentReleasedEvent event) {
        updateStatus(event.invoiceId(), InvoiceStatus.PENDING_PAYMENT);
    }

    private void updateStatus(String invoiceId, InvoiceStatus status) {
        invoiceRepository.findById(invoiceId)
                .ifPresent(invoice -> {
                    invoice.setStatus(status);
                    invoice.markUpdated();
                    invoiceRepository.save(invoice);
                });
    }

    private static boolean hasValidSnapshotPrice(InvoiceCreatedEvent event) {
        return event.snapshotPrice() != null
                && event.snapshotPrice().compareTo(BigDecimal.ZERO) >= 0;
    }
}
