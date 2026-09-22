package com.clinic.c46.booking.billing.application.service;

import com.clinic.c46.booking.billing.application.port.out.PaymentGateway;
import com.clinic.c46.booking.billing.application.port.out.StaffDirectory;
import com.clinic.c46.booking.billing.application.port.out.PaymentGatewayFactory;
import com.clinic.c46.booking.billing.application.dto.CreateTransactionRequest;
import com.clinic.c46.booking.billing.application.dto.CreateTransactionResponse;
import com.clinic.c46.booking.billing.application.dto.InvoiceDto;
import com.clinic.c46.booking.billing.domain.aggregate.PaymentMethod;
import com.clinic.c46.booking.billing.domain.command.ConfirmTransactionCommand;
import com.clinic.c46.booking.billing.domain.command.CreateTransactionCommand;
import com.clinic.c46.booking.billing.domain.command.InitiatePaymentCommand;
import com.clinic.c46.booking.billing.domain.exception.PaymentAlreadyInProgressException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Observable behaviour of createTransaction.
 *
 * <p>The service must ask {@code InvoiceAggregate} first: deciding from the read model is a
 * check-then-act on eventually consistent data and lets two concurrent requests issue two payment
 * URLs for one invoice.
 */
class TransactionServicePaymentGuardTest {

    private static final String INVOICE_ID = "inv-1";
    private static final String STAFF_ID = "staff-1";
    private static final String CLIENT_IP = "127.0.0.1";
    private static final BigDecimal AMOUNT = BigDecimal.valueOf(500_000);

    private CommandGateway commandGateway;
    private QueryGateway queryGateway;
    private PaymentGateway paymentGateway;
    private TransactionServiceImpl service;

    @BeforeEach
    void setUp() {
        commandGateway = Mockito.mock(CommandGateway.class);
        queryGateway = Mockito.mock(QueryGateway.class);
        paymentGateway = Mockito.mock(PaymentGateway.class);
        PaymentGatewayFactory factory = Mockito.mock(PaymentGatewayFactory.class);
        when(factory.get(any(PaymentMethod.class))).thenReturn(paymentGateway);
        when(paymentGateway.generateURL(anyString(), any(BigDecimal.class), anyString()))
                .thenReturn("https://vnpay.test/pay?tx=1");

        StaffDirectory staffDirectory = Mockito.mock(StaffDirectory.class);
        when(staffDirectory.exists(anyString())).thenReturn(CompletableFuture.completedFuture(Boolean.TRUE));

        service = new TransactionServiceImpl(commandGateway, queryGateway, factory, staffDirectory);
        // GetInvoiceByIdQuery di qua overload query(Object, ResponseType)
        when(queryGateway.query(any(Object.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(Optional.of(invoice())));
    }

    private static InvoiceDto invoice() {
        return new InvoiceDto(INVOICE_ID, "pat-1", java.util.Set.of(), AMOUNT, "PENDING_PAYMENT");
    }

    private static CreateTransactionRequest request(String method) {
        CreateTransactionRequest r = new CreateTransactionRequest();
        r.setInvoiceId(INVOICE_ID);
        r.setPaymentMethod(method);
        return r;
    }

    private void acceptAllCommands() {
        when(commandGateway.send(any())).thenReturn(CompletableFuture.completedFuture(null));
    }

    // --- C3 -----------------------------------------------------------------

    @Test
    @DisplayName("C3: MUST ask InvoiceAggregate BEFORE creating a transaction")
    void asksTheInvoiceAggregateBeforeCreatingATransaction() {
        acceptAllCommands();

        service.createTransaction(STAFF_ID, request("VNPAY"), CLIENT_IP).join();

        InOrder order = Mockito.inOrder(commandGateway);
        order.verify(commandGateway).send(any(InitiatePaymentCommand.class));
        order.verify(commandGateway).send(any(CreateTransactionCommand.class));
    }

    @Test
    @DisplayName("C3: aggregate rejects -> no transaction, no payment URL")
    void doesNotCreateATransactionWhenTheInvoiceRejectsThePayment() {
        acceptAllCommands();
        when(commandGateway.send(any(InitiatePaymentCommand.class)))
                .thenReturn(CompletableFuture.failedFuture(
                        new PaymentAlreadyInProgressException(INVOICE_ID, "tx-dang-chay")));

        assertThatThrownBy(() -> service.createTransaction(STAFF_ID, request("VNPAY"), CLIENT_IP).join())
                .isInstanceOf(CompletionException.class)
                .hasCauseInstanceOf(PaymentAlreadyInProgressException.class);

        verify(commandGateway, never()).send(any(CreateTransactionCommand.class));
        verify(paymentGateway, never()).generateURL(anyString(), any(BigDecimal.class), anyString());
    }

    @Test
    @DisplayName("C3: InitiatePaymentCommand carries the right invoiceId, transactionId and amount")
    void initiateCommandCarriesTheRightData() {
        acceptAllCommands();

        CreateTransactionResponse response =
                service.createTransaction(STAFF_ID, request("VNPAY"), CLIENT_IP).join();

        var captor = org.mockito.ArgumentCaptor.forClass(InitiatePaymentCommand.class);
        verify(commandGateway).send(captor.capture());
        InitiatePaymentCommand cmd = captor.getValue();

        assertThat(cmd.invoiceId()).isEqualTo(INVOICE_ID);
        assertThat(cmd.transactionId()).isEqualTo(response.transactionId());
        assertThat(cmd.amount()).isEqualByComparingTo(AMOUNT);
        assertThat(cmd.paymentMethod()).isEqualTo("VNPAY");
    }

    @Test
    @DisplayName("C3: the payment URL is only issued AFTER the aggregate approves")
    void generatesThePaymentUrlOnlyAfterApproval() {
        acceptAllCommands();

        CreateTransactionResponse response =
                service.createTransaction(STAFF_ID, request("VNPAY"), CLIENT_IP).join();

        assertThat(response.paymentUrl()).isEqualTo("https://vnpay.test/pay?tx=1");
        verify(paymentGateway).generateURL(Mockito.eq(response.transactionId()),
                any(BigDecimal.class), anyString());
    }

    // --- tien mat ------------------------------------------------------------

    @Test
    @DisplayName("Cash: still goes through InitiatePayment, then creates and confirms immediately")
    void cashPaymentAlsoGoesThroughTheInvoiceGuard() {
        acceptAllCommands();

        service.createTransaction(STAFF_ID, request("CASH"), CLIENT_IP).join();

        InOrder order = Mockito.inOrder(commandGateway);
        order.verify(commandGateway).send(any(InitiatePaymentCommand.class));
        order.verify(commandGateway).send(any(CreateTransactionCommand.class));
        order.verify(commandGateway).send(any(ConfirmTransactionCommand.class));
    }

    @Test
    @DisplayName("Cash: no payment URL is issued")
    void cashPaymentHasNoPaymentUrl() {
        acceptAllCommands();

        CreateTransactionResponse response =
                service.createTransaction(STAFF_ID, request("CASH"), CLIENT_IP).join();

        assertThat(response.paymentUrl()).isEmpty();
        verify(paymentGateway, never()).generateURL(anyString(), any(BigDecimal.class), anyString());
    }
}
