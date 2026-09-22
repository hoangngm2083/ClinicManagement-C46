package com.clinic.c46.booking.billing.application.port.in;

import com.clinic.c46.booking.billing.application.dto.ConfirmTransactionRequest;
import com.clinic.c46.booking.billing.application.dto.CreateTransactionRequest;
import com.clinic.c46.booking.billing.application.dto.CreateTransactionResponse;

import java.util.concurrent.CompletableFuture;

public interface TransactionService {
    CompletableFuture<CreateTransactionResponse> createTransaction(String staffId, CreateTransactionRequest request,
            String clientIp);

    CompletableFuture<Void> confirmTransaction(ConfirmTransactionRequest request);
}
