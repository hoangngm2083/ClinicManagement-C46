package com.clinic.c46.booking.billing.infrastructure.adapter.persistence.jpa.projector;

import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.booking.contract.event.TransactionCompletedEvent;
import com.clinic.c46.booking.billing.domain.aggregate.PaymentMethod;
import com.clinic.c46.booking.billing.domain.aggregate.TransactionStatus;
import com.clinic.c46.booking.billing.domain.event.TransactionCreatedEvent;
import com.clinic.c46.booking.billing.infrastructure.adapter.persistence.jpa.projection.TransactionProjection;
import com.clinic.c46.booking.billing.application.port.out.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ProcessingGroup("com.clinic.c46.booking.billing.infrastructure.adapter.persistence.projector")
public class TransactionProjector {
    private final TransactionRepository transactionRepository;

    @EventHandler
    public void on(TransactionCreatedEvent event) {


        TransactionProjection projection = new TransactionProjection();
        projection.setId(event.transactionId());
        projection.setInvoiceId(event.invoiceId());
        projection.setStaffId(event.staffId());
        projection.setAmount(event.amount());
        projection.setPaymentMethod(PaymentMethod.valueOf(event.paymentMethod()));
        projection.setStatus(TransactionStatus.PENDING);
        projection.markCreated();
        transactionRepository.save(projection);
    }

    @EventHandler
    public void on(TransactionCompletedEvent event) {
        transactionRepository.findById(event.transactionId())
                .ifPresent(transaction -> {
                    transaction.setStatus(TransactionStatus.valueOf(event.transactionStatus()));
                    transaction.setGatewayTransactionId(event.gatewayTransactionId());
                    transaction.markUpdated();
                    transactionRepository.save(transaction);
                });
    }

}
