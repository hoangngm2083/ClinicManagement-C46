package com.clinic.c46.booking.billing.infrastructure.adapter.payment;

import com.clinic.c46.booking.billing.application.port.out.PaymentGateway;
import com.clinic.c46.booking.billing.application.port.out.PaymentGatewayFactory;
import com.clinic.c46.booking.billing.domain.aggregate.PaymentMethod;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PaymentGatewayFactoryImpl implements PaymentGatewayFactory {
    private final VNPayPaymentGateway vNPayPaymentGateway;

    @Override
    public PaymentGateway get(PaymentMethod paymentMethod) {
        return switch (paymentMethod) {
            case VNPAY -> vNPayPaymentGateway;
            default -> vNPayPaymentGateway;
        };
    }
}
