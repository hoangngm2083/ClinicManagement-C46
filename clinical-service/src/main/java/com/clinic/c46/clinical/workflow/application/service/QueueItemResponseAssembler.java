package com.clinic.c46.clinical.workflow.application.service;

import com.clinic.c46.clinical.contract.dto.MedicalFormDto;
import com.clinic.c46.clinical.examination.application.port.in.ExamDetailsLookup;
import com.clinic.c46.clinical.workflow.application.dto.MedicalFormDetailsBase;
import com.clinic.c46.clinical.workflow.application.dto.MedicalFormWithExamDetailsDto;
import com.clinic.c46.clinical.workflow.application.dto.MedicalFormWithInvoiceDetailsDto;
import com.clinic.c46.clinical.workflow.application.dto.QueueItemResponse;
import com.clinic.c46.clinical.workflow.application.dto.ServiceRepDto;
import com.clinic.c46.clinical.workflow.application.port.out.InvoiceLookup;
import com.clinic.c46.clinical.workflow.application.port.out.MedicalFormViewRepository;
import com.clinic.c46.clinical.workflow.application.port.out.ServiceRepViewRepository;
import com.clinic.c46.clinical.workflow.domain.aggregate.QueueItemAggregate;
import com.clinic.c46.clinical.workflow.domain.aggregate.QueueItemType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Builds the doctor's and receptionist's view of a queue item: what the item is about depends on its type, and the
 * payment request has no service record behind it.
 *
 * <p>The examination comes from this service's own examination area by a direct call; only the invoice leaves the
 * process, and it does so behind {@link InvoiceLookup}.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class QueueItemResponseAssembler {

    /** Sentinel service id of the reception payment item, which is ordered ahead of every real service. */
    private static final String PAYMENT_REQUEST = "PAYMENT_REQUEST";
    private static final int PAYMENT_REQUEST_PRIORITY = 9999;

    private final MedicalFormViewRepository medicalFormViewRepository;
    private final ServiceRepViewRepository serviceRepViewRepository;
    private final MedicalFormMapper medicalFormMapper;
    private final ServiceMapper serviceMapper;
    private final ExamDetailsLookup examDetailsLookup;
    private final InvoiceLookup invoiceLookup;

    public CompletableFuture<QueueItemResponse> assemble(String queueItemId, String medicalFormId, QueueItemType type,
            String serviceId) {
        return medicalFormDetails(medicalFormId, type).thenApply(medicalForm -> QueueItemResponse.builder()
                .queueItemId(queueItemId)
                .medicalForm(medicalForm)
                .requestedService(requestedService(serviceId))
                .type(type)
                .build());
    }

    private CompletableFuture<Optional<MedicalFormDetailsBase>> medicalFormDetails(String medicalFormId,
            QueueItemType type) {
        Optional<MedicalFormDto> medicalForm = medicalFormViewRepository.findById(medicalFormId)
                .map(medicalFormMapper::toDto);

        if (medicalForm.isEmpty()) {
            log.warn("[QueueItemResponseAssembler] Medical form not found for id: {}", medicalFormId);
            return CompletableFuture.completedFuture(Optional.empty());
        }

        return switch (type) {
            case EXAM_SERVICE -> withExamination(medicalForm.get());
            case RECEPTION_PAYMENT -> withInvoice(medicalForm.get());
        };
    }

    private CompletableFuture<Optional<MedicalFormDetailsBase>> withExamination(MedicalFormDto medicalForm) {
        return CompletableFuture.completedFuture(Optional.of(MedicalFormWithExamDetailsDto.builder()
                .id(medicalForm.id())
                .medicalFormStatus(medicalForm.medicalFormStatus())
                .examination(examDetailsLookup.findDetailsById(medicalForm.examinationId()))
                .build()));
    }

    private CompletableFuture<Optional<MedicalFormDetailsBase>> withInvoice(MedicalFormDto medicalForm) {
        String invoiceId = medicalForm.invoiceId();
        if (invoiceId == null || invoiceId.isEmpty()) {
            log.warn("[QueueItemResponseAssembler] No invoice associated with medical form: {}", medicalForm.id());
            return CompletableFuture.completedFuture(Optional.of(MedicalFormWithInvoiceDetailsDto.builder()
                    .id(medicalForm.id())
                    .medicalFormStatus(medicalForm.medicalFormStatus())
                    .invoice(Optional.empty())
                    .build()));
        }

        return invoiceLookup.findDetailsById(invoiceId)
                .thenApply(invoice -> Optional.of(MedicalFormWithInvoiceDetailsDto.builder()
                        .id(medicalForm.id())
                        .medicalFormStatus(medicalForm.medicalFormStatus())
                        .invoice(invoice)
                        .build()));
    }

    private Optional<ServiceRepDto> requestedService(String serviceId) {
        if (PAYMENT_REQUEST.equals(serviceId)) {
            return Optional.of(ServiceRepDto.builder()
                    .serviceId(PAYMENT_REQUEST)
                    .name(PAYMENT_REQUEST)
                    .departmentId(QueueItemAggregate.RECEPTION_QUEUE_ID)
                    .processingPriority(PAYMENT_REQUEST_PRIORITY)
                    .formTemplate(null)
                    .build());
        }
        return serviceRepViewRepository.findById(serviceId).map(serviceMapper::toDto);
    }
}
