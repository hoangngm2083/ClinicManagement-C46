package com.clinic.c46.booking.billing.application.saga;

import org.axonframework.config.ProcessingGroup;
import org.axonframework.spring.stereotype.Saga;

@Saga
@ProcessingGroup("PaymentProcessingSagaProcessor")
public class PaymentProcessingSaga {
}
