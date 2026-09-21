package com.clinic.c46.booking.billing.application.service;

import com.clinic.c46.booking.billing.domain.aggregate.PaymentMethod;

public interface PaymentGatewayFactory {

    PaymentGateway get(PaymentMethod paymentMethod);


}
