package com.clinic.c46.clinical.workflow.infrastructure.adapter.external.booking;

import com.clinic.c46.booking.contract.dto.InvoiceDetailsDto;
import com.clinic.c46.booking.contract.query.GetInvoiceDetailsByIdQuery;
import com.clinic.c46.clinical.workflow.application.port.out.InvoiceLookup;
import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

@Component
@RequiredArgsConstructor
public class BookingInvoiceAdapter implements InvoiceLookup {

    private final QueryGateway queryGateway;

    @Override
    public CompletableFuture<Optional<InvoiceDetailsDto>> findDetailsById(String invoiceId) {
        return queryGateway.query(new GetInvoiceDetailsByIdQuery(invoiceId),
                ResponseTypes.optionalInstanceOf(InvoiceDetailsDto.class));
    }
}
