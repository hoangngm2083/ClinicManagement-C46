package com.clinic.c46.booking.billing.application.handler;

import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.platform.contract.command.SendInvoiceEmailCommand;
import com.clinic.c46.booking.contract.dto.InvoiceDetailsDto;
import com.clinic.c46.booking.contract.event.TransactionCompletedEvent;
import com.clinic.c46.booking.contract.query.GetInvoiceDetailsByIdQuery;
import com.clinic.c46.booking.billing.domain.aggregate.TransactionStatus;
import com.clinic.c46.booking.billing.domain.command.MarkInvoicePaidCommand;
import com.clinic.c46.booking.billing.domain.command.ReleasePaymentCommand;
import com.clinic.c46.booking.billing.domain.event.InvoicePaidEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Slf4j
@RequiredArgsConstructor
@Service
@ProcessingGroup("com.clinic.c46.booking.billing.application.handler")
public class PaymentEventHandler {
    private final CommandGateway commandGateway;
    private final QueryGateway queryGateway;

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

    @EventHandler
    public void on(InvoicePaidEvent event) {
        log.info("[PaymentEventHandler] Invoice paid: {}. Sending email...", event.getInvoiceId());

        GetInvoiceDetailsByIdQuery query = new GetInvoiceDetailsByIdQuery(event.getInvoiceId());
        queryGateway.query(query, ResponseTypes.optionalInstanceOf(InvoiceDetailsDto.class))
                .thenAccept(invoiceOpt -> {
                    if (invoiceOpt.isEmpty()) {
                        log.warn("[PaymentEventHandler] Invoice not found: {}", event.getInvoiceId());
                        return;
                    }

                    InvoiceDetailsDto invoice = invoiceOpt.get();
                    if (invoice.patientEmail() == null || invoice.patientEmail().isEmpty()) {
                        log.warn("[PaymentEventHandler] Patient email is missing for invoice: {}",
                                event.getInvoiceId());
                        return;
                    }

                    String notificationId = UUID.randomUUID().toString();
                    SendInvoiceEmailCommand command = SendInvoiceEmailCommand.builder()
                            .notificationId(notificationId)
                            .invoiceId(event.getInvoiceId())
                            .recipientEmail(invoice.patientEmail())
                            .build();

                    commandGateway.send(command)
                            .whenComplete((__, throwable) -> {
                                if (throwable != null) {
                                    log.error(
                                            "[PaymentEventHandler] Failed to send invoice email command for InvoiceId: {}",
                                            event.getInvoiceId(), throwable);
                                }
                            });
                    log.info("[PaymentEventHandler] Sent email command for invoice: {}", event.getInvoiceId());
                });
    }
}
