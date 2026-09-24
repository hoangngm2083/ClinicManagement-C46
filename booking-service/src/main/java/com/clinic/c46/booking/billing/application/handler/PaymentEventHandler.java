package com.clinic.c46.booking.billing.application.handler;

import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.booking.contract.event.TransactionCompletedEvent;
import com.clinic.c46.booking.billing.domain.aggregate.TransactionStatus;
import com.clinic.c46.booking.billing.domain.command.MarkInvoicePaidCommand;
import com.clinic.c46.booking.billing.domain.command.ReleasePaymentCommand;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Service;

@Slf4j
@RequiredArgsConstructor
@Service
@ProcessingGroup("com.clinic.c46.booking.billing.application.handler")
public class PaymentEventHandler {
    private final CommandGateway commandGateway;

    @EventHandler
    public void on(TransactionCompletedEvent event) {
        TransactionStatus transactionStatus = TransactionStatus.valueOf(event.transactionStatus());

        if (transactionStatus.equals(TransactionStatus.FAILED)) {
            // Transaction failed -> MUST release the lock, otherwise the invoice is stuck in
            // PAYMENT_IN_PROGRESS forever and the patient can never pay again.
            commandGateway.send(ReleasePaymentCommand.builder()
                            .invoiceId(event.invoiceId())
                            .transactionId(event.transactionId())
                            .reason("TRANSACTION_FAILED")
                            .build())
                    .whenComplete((__, throwable) -> {
                        if (throwable != null) {
                            log.error("Failed to release payment lock for InvoiceId: {}", event.invoiceId(),
                                    throwable);
                        }
                    });
            return;
        }

        // Send Command immediately.
        // Aggregate (Command Handler) will automatically check the current state.
        MarkInvoicePaidCommand command = new MarkInvoicePaidCommand(event.invoiceId(), event.transactionId());

        commandGateway.send(command)
                .whenComplete((__, throwable) -> {
                    if (throwable != null) {
                        // Log an explicit error if Command cannot be sent or Aggregate rejects
                        log.error("Failed to mark invoice paid command for InvoiceId: {}", event.invoiceId(),
                                throwable);
                    }
                });
    }

    // The invoice receipt email is triggered off InvoicePaidEvent by platform's own policy now
    // (docs/refactor/03-step3-cross-bc-commands.md#3.3) - nothing to send here.
}
