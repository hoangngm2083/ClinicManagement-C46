package com.clinic.c46.booking.billing.application.service;

import com.clinic.c46.booking.billing.application.port.in.TransactionService;
import com.clinic.c46.booking.billing.application.port.out.PaymentGateway;
import com.clinic.c46.booking.billing.application.port.out.PaymentGatewayFactory;
import com.clinic.c46.platform.starter.exception.ResourceNotFoundException;
import com.clinic.c46.booking.billing.application.port.out.StaffDirectory;
import com.clinic.c46.booking.billing.application.dto.*;
import com.clinic.c46.booking.billing.application.query.GetInvoiceByIdQuery;
import com.clinic.c46.booking.billing.application.query.GetTransactionByIdQuery;
import com.clinic.c46.booking.billing.domain.aggregate.InvoiceStatus;
import com.clinic.c46.booking.billing.domain.aggregate.PaymentMethod;
import com.clinic.c46.booking.billing.domain.aggregate.TransactionStatus;
import com.clinic.c46.booking.billing.domain.command.ConfirmTransactionCommand;
import com.clinic.c46.booking.billing.domain.command.InitiatePaymentCommand;
import com.clinic.c46.booking.billing.domain.exception.InvoiceAlreadyPaidException;
import com.clinic.c46.booking.billing.domain.command.CreateTransactionCommand;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionServiceImpl implements TransactionService {

    private final CommandGateway commandGateway;
    private final QueryGateway queryGateway;
    private final PaymentGatewayFactory paymentGatewayFactory;
    private final StaffDirectory staffDirectory;

    /**
     * Creates a payment transaction for an invoice.
     *
     * <p>The read model is only used for the amount and a fast user-facing error; the real decision
     * belongs to {@code InvoiceAggregate} via {@link InitiatePaymentCommand}. A transaction is
     * created and a payment URL issued only after the aggregate approves.
     */
    @Override
    public CompletableFuture<CreateTransactionResponse> createTransaction(String staffId,
            CreateTransactionRequest request, String clientIp) {
        // 1. Prepare Async Checks (Run in parallel to optimize performance)
        CompletableFuture<Void> staffCheck = checkStaffExists(staffId);
        CompletableFuture<InvoiceDto> invoiceFetch = getInvoice(request.getInvoiceId());

        // 2. Combine the results and process the main logic
        return staffCheck.thenCombine(invoiceFetch, (__, invoice) -> invoice)
                .thenCompose(invoice -> {
                    // Fail-fast for UX only; NOT the guard - see InitiatePaymentCommand below.
                    if (InvoiceStatus.valueOf(invoice.status()) == InvoiceStatus.PAYED) {
                        throw new InvoiceAlreadyPaidException(invoice.invoiceId());
                    }
                    return processTransactionPayment(staffId, invoice, request, clientIp);
                });
    }

    @Override
    public CompletableFuture<Void> confirmTransaction(ConfirmTransactionRequest request) {

        CompletableFuture<Optional<TransactionDto>> transFeature = queryGateway.query(
                new GetTransactionByIdQuery(request.transactionId()),
                ResponseTypes.optionalInstanceOf(TransactionDto.class));

        return transFeature.thenCompose((transactionDtoOpt) -> {

            TransactionDto transactionDto = transactionDtoOpt.orElseThrow(
                    () -> new ResourceNotFoundException("Giao dịch"));

            if (TransactionStatus.valueOf(transactionDto.getStatus()) != TransactionStatus.PENDING) {
                throw new IllegalStateException("Giao dịch đã được hoàn thành trước đó!");
            }

            ConfirmTransactionCommand confirmTransactionCommand = new ConfirmTransactionCommand(request.transactionId(),
                    request.gatewayTransactionId(), request.isSuccess());

            return commandGateway.send(confirmTransactionCommand);
        });


    }


    private CompletableFuture<Void> checkStaffExists(String staffId) {
        return staffDirectory.exists(staffId)
                .thenAccept(isExists -> {
                    if (Boolean.FALSE.equals(isExists)) {
                        throw new ResourceNotFoundException("Nhân viên");
                    }
                });
    }

    private CompletableFuture<InvoiceDto> getInvoice(String invoiceId) {
        return queryGateway.query(new GetInvoiceByIdQuery(invoiceId),
                        ResponseTypes.optionalInstanceOf(InvoiceDto.class))
                .thenApply(opt -> opt.orElseThrow(() -> new ResourceNotFoundException("Hóa đơn")));
    }

    private CompletableFuture<CreateTransactionResponse> processTransactionPayment(String staffId, InvoiceDto invoice,
            CreateTransactionRequest request, String clientIp) {
        String transactionId = UUID.randomUUID()
                .toString();
        PaymentMethod method = PaymentMethod.valueOf(request.getPaymentMethod());

        CreateTransactionCommand createCommand = CreateTransactionCommand.builder()
                .transactionId(transactionId)
                .invoiceId(request.getInvoiceId())
                .staffId(staffId)
                .amount(invoice.totalAmount())
                .paymentMethod(request.getPaymentMethod())
                .build();

        // Take the lock on InvoiceAggregate FIRST. If the invoice is paid or already has a
        // running transaction this future fails and nothing below executes.
        InitiatePaymentCommand initiateCommand = InitiatePaymentCommand.builder()
                .invoiceId(request.getInvoiceId())
                .transactionId(transactionId)
                .paymentMethod(request.getPaymentMethod())
                .amount(invoice.totalAmount())
                .build();

        return commandGateway.send(initiateCommand)
                .thenCompose(__ -> method == PaymentMethod.CASH
                        ? handleCashPayment(createCommand, transactionId)
                        : handleGatewayPayment(createCommand, transactionId, invoice, clientIp, method));
    }

    private CompletableFuture<CreateTransactionResponse> handleCashPayment(CreateTransactionCommand createCommand,
            String transactionId) {
        ConfirmTransactionCommand confirmCommand = ConfirmTransactionCommand.builder()
                .transactionId(transactionId)
                .gatewayTransactionId("")
                .paymentSuccessful(true)
                .build();

        return commandGateway.send(createCommand)
                .thenCompose(__ -> commandGateway.send(confirmCommand))
                .thenApply(__ -> CreateTransactionResponse.builder()
                        .transactionId(transactionId)
                        .paymentUrl("")
                        .build());
    }

    private CompletableFuture<CreateTransactionResponse> handleGatewayPayment(CreateTransactionCommand createCommand,
            String transactionId, InvoiceDto invoice, String clientIp, PaymentMethod method) {

        // Issue the payment URL only after the aggregate approved.
        return commandGateway.send(createCommand)
                .thenApply(__ -> {
                    PaymentGateway gateway = paymentGatewayFactory.get(method);
                    String paymentUrl = gateway.generateURL(transactionId, invoice.totalAmount(), clientIp);
                    return CreateTransactionResponse.builder()
                            .transactionId(transactionId)
                            .paymentUrl(paymentUrl)
                            .build();
                });
    }
}
