package com.clinic.c46.clinical.examination.infrastructure.adapter.external.booking;

import com.clinic.c46.booking.contract.query.ExistsServiceByIdQuery;
import com.clinic.c46.clinical.examination.application.port.out.MedicalServiceCatalog;
import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

@Component
@RequiredArgsConstructor
public class BookingServiceCatalogAdapter implements MedicalServiceCatalog {

    private final QueryGateway queryGateway;

    @Override
    public CompletableFuture<Boolean> exists(String serviceId) {
        return queryGateway.query(new ExistsServiceByIdQuery(serviceId), ResponseTypes.instanceOf(Boolean.class));
    }
}
