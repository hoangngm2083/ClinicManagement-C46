package com.clinic.c46.booking.billing.infrastructure.adapter.axon.query;

import com.clinic.c46.booking.billing.application.dto.PaymentMethodDto;
import com.clinic.c46.booking.billing.application.query.GetAllPaymentMethodsQuery;
import com.clinic.c46.booking.billing.domain.aggregate.PaymentMethod;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class PaymentMethodQueryHandler {


    @QueryHandler
    public List<PaymentMethodDto> handle(GetAllPaymentMethodsQuery query) {
        return Arrays.stream(PaymentMethod.values())
                .map(paymentMethod -> new PaymentMethodDto(paymentMethod.getCode(), paymentMethod.getName()))
                .collect(Collectors.toList());
    }

}
