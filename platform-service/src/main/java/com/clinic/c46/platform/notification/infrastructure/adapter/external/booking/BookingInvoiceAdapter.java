package com.clinic.c46.platform.notification.infrastructure.adapter.external.booking;

import com.clinic.c46.booking.contract.dto.InvoiceDetailsDto;
import com.clinic.c46.booking.contract.query.GetInvoiceDetailsByIdQuery;
import com.clinic.c46.platform.notification.application.port.out.InvoiceLookup;
import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class BookingInvoiceAdapter implements InvoiceLookup {

    private final QueryGateway queryGateway;

    @Override
    public Optional<InvoiceDetailsDto> findDetailsById(String invoiceId) {
        return queryGateway.query(new GetInvoiceDetailsByIdQuery(invoiceId),
                        ResponseTypes.optionalInstanceOf(InvoiceDetailsDto.class))
                .join();
    }
}
