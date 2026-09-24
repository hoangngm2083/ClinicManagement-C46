package com.clinic.c46.booking.billing.infrastructure.adapter.persistence.jpa.projector;


import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.clinical.contract.dto.MedicalFormDto;
import com.clinic.c46.booking.contract.dto.MedicalPackageDTO;
import com.clinic.c46.booking.contract.event.InvoiceCreatedEvent;
import com.clinic.c46.platform.starter.exception.ResourceNotFoundException;
import com.clinic.c46.clinical.contract.query.GetMedicalFormByIdQuery;
import com.clinic.c46.booking.contract.query.GetAllPackagesInIdsQuery;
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
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Builds the invoice read model.
 *
 * <p>Handlers here MUST stay synchronous. Finishing with {@code future.thenAccept(this::save)}
 * lets Axon commit the token before the row is written: a crash in between loses the invoice for
 * good (replay will not redo it) and the RECEPTION_PAYMENT step hangs forever. It also runs the
 * save outside the UnitOfWork and swallows every exception.
 *
 * <p>Known coupling: this handler queries ExaminationFlowService and MedicalPackageService, so
 * PaymentService cannot project events on its own. Better would be to carry {@code patientId} +
 * {@code packageIds} on {@code MedicalFormBillingRequestedEvent} (the saga already has them).
 */
@Component
@RequiredArgsConstructor
@Slf4j
@ProcessingGroup("com.clinic.c46.booking.billing.infrastructure.adapter.persistence.projector")
public class InvoiceProjector {

    private final InvoiceRepository invoiceRepository;
    private final QueryGateway queryGateway;

    @EventHandler
    public void on(InvoiceCreatedEvent event) {
        MedicalFormDto medicalForm = fetchMedicalForm(event.medicalFormId());
        Set<MedicalPackageRep> packages = fetchPackages(medicalForm.packageIds());

        BigDecimal totalAmount = hasValidSnapshotPrice(event)
                // Price agreed at booking time - unaffected by later package price changes.
                ? event.snapshotPrice()
                : packages.stream()
                        .map(MedicalPackageRep::price)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

        InvoiceProjection projection = InvoiceProjection.builder()
                .id(event.invoiceId())
                .patientId(medicalForm.patientId())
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

    /** Synchronous on purpose: the error must escape so Axon can retry or park it in the DLQ. */
    private MedicalFormDto fetchMedicalForm(String medicalFormId) {
        return queryGateway.query(new GetMedicalFormByIdQuery(medicalFormId),
                        ResponseTypes.optionalInstanceOf(MedicalFormDto.class))
                .join()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy phiếu khám bệnh: " + medicalFormId));
    }

    private Set<MedicalPackageRep> fetchPackages(Set<String> packageIds) {
        List<MedicalPackageDTO> packages = queryGateway.query(new GetAllPackagesInIdsQuery(packageIds),
                        ResponseTypes.multipleInstancesOf(MedicalPackageDTO.class))
                .join();

        return packages.stream()
                .map(dto -> new MedicalPackageRep(dto.medicalPackageId(), dto.name(),
                        dto.price(), dto.priceVersion()))
                .collect(Collectors.toSet());
    }
}
