package com.clinic.c46.booking.billing.infrastructure.adapter.axon.query;

import com.clinic.c46.booking.contract.dto.InvoiceDetailsDto;
import com.clinic.c46.booking.contract.dto.MedicalPackageRepDto;
import com.clinic.c46.booking.contract.query.GetInvoiceDetailsByIdQuery;
import com.clinic.c46.booking.billing.application.port.out.PatientContactLookup;
import com.clinic.c46.clinical.contract.dto.PatientDto;
import com.clinic.c46.booking.billing.infrastructure.adapter.persistence.jpa.projection.InvoiceProjection;
import com.clinic.c46.booking.billing.infrastructure.adapter.persistence.jpa.projection.MedicalPackageRep;
import com.clinic.c46.booking.billing.application.port.out.InvoiceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class InvoiceDetailsQueryHandler {

        private final InvoiceRepository invoiceRepository;
        private final PatientContactLookup patientContacts;

        @QueryHandler
        public CompletableFuture<Optional<InvoiceDetailsDto>> handle(GetInvoiceDetailsByIdQuery query) {
                log.info("[InvoiceDetailsQueryHandler.handle] START: Getting invoice details for invoiceId={}",
                                query.invoiceId());

                Optional<InvoiceProjection> invoiceOptional = invoiceRepository.findById(query.invoiceId());

                if (invoiceOptional.isEmpty()) {
                        log.warn("[InvoiceDetailsQueryHandler.handle] Invoice NOT found for invoiceId={}",
                                        query.invoiceId());
                        return CompletableFuture.completedFuture(Optional.empty());
                }

                InvoiceProjection invoice = invoiceOptional.get();
                log.info(
                                "[InvoiceDetailsQueryHandler.handle] Invoice found: id={}, patientId={}, status={}, totalAmount={}",
                                invoice.getId(), invoice.getPatientId(), invoice.getStatus(), invoice.getTotalAmount());

                // Convert MedicalPackageRep to MedicalPackageRepDto
                Set<MedicalPackageRepDto> medicalPackageDtos = invoice.getMedicalPackages().stream()
                                .map(this::toMedicalPackageRepDto)
                                .collect(Collectors.toSet());

                InvoiceDetailsDto.InvoiceDetailsDtoBuilder details = InvoiceDetailsDto.builder()
                                .invoiceId(invoice.getId())
                                .patientId(invoice.getPatientId())
                                .medicalPackages(medicalPackageDtos)
                                .totalAmount(invoice.getTotalAmount())
                                .status(invoice.getStatus().toString());

                // Not awaited: this thread answers other queries while clinical is asked.
                return patientContacts.findContact(invoice.getPatientId())
                                .exceptionally(ex -> {
                                        log.warn("[InvoiceDetailsQueryHandler.handle] No patient contact: patientId={}",
                                                        invoice.getPatientId(), ex);
                                        return Optional.empty();
                                })
                                .thenApply(patient -> Optional.of(details
                                                .patientName(patient.map(PatientDto::name).orElse(null))
                                                .patientEmail(patient.map(PatientDto::email).orElse(null))
                                                .patientPhone(patient.map(PatientDto::phone).orElse(null))
                                                .build()));
        }

        private MedicalPackageRepDto toMedicalPackageRepDto(MedicalPackageRep rep) {
                return MedicalPackageRepDto.builder()
                                .id(rep.id())
                                .name(rep.name())
                                .price(rep.price())
                                .priceVersion(rep.priceVersion())
                                .build();
        }
}
