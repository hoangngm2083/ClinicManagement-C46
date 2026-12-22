package com.clinic.c46.booking.billing.infrastructure.adapter.axon.query;

import com.clinic.c46.booking.contract.dto.InvoiceDetailsDto;
import com.clinic.c46.booking.contract.dto.MedicalPackageRepDto;
import com.clinic.c46.booking.contract.query.GetInvoiceDetailsByIdQuery;
import com.clinic.c46.booking.patient.application.dto.PatientInfo;
import com.clinic.c46.booking.patient.application.port.in.PatientReadService;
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
        private final PatientReadService patientReadService;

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

                PatientInfo patient = patientReadService.findById(invoice.getPatientId())
                                .orElse(null);
                if (patient == null) {
                        log.warn("[InvoiceDetailsQueryHandler.handle] Patient not found: patientId={}, invoice={}",
                                        invoice.getPatientId(), invoice.getId());
                }

                // Convert MedicalPackageRep to MedicalPackageRepDto
                Set<MedicalPackageRepDto> medicalPackageDtos = invoice.getMedicalPackages().stream()
                                .map(this::toMedicalPackageRepDto)
                                .collect(Collectors.toSet());

                InvoiceDetailsDto invoiceDetails = InvoiceDetailsDto.builder()
                                .invoiceId(invoice.getId())
                                .patientId(invoice.getPatientId())
                                .patientName(patient != null ? patient.name() : null)
                                .patientEmail(patient != null ? patient.email() : null)
                                .patientPhone(patient != null ? patient.phone() : null)
                                .medicalPackages(medicalPackageDtos)
                                .totalAmount(invoice.getTotalAmount())
                                .status(invoice.getStatus().toString())
                                .build();

                log.info("[InvoiceDetailsQueryHandler.handle] SUCCESS: Returning invoice details for invoiceId={}",
                                query.invoiceId());
                return CompletableFuture.completedFuture(Optional.of(invoiceDetails));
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
