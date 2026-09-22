package com.clinic.c46.booking.billing.application.port.out;

import com.clinic.c46.booking.billing.domain.aggregate.PaymentMethod;

public interface PaymentGatewayFactory {

    PaymentGateway get(PaymentMethod paymentMethod);


}
