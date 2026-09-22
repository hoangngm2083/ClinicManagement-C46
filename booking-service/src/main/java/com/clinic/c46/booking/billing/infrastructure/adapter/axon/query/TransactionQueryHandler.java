package com.clinic.c46.booking.billing.infrastructure.adapter.axon.query;

import com.clinic.c46.booking.billing.application.dto.TransactionDto;
import com.clinic.c46.booking.billing.application.dto.TransactionStatusDto;
import com.clinic.c46.booking.billing.application.query.ExistsTransactionOfInvoiceQuery;
import com.clinic.c46.booking.billing.application.query.GetAllTransactionsQuery;
import com.clinic.c46.booking.billing.application.query.GetTransactionByIdQuery;
import com.clinic.c46.booking.billing.application.query.GetTransactionStatusQuery;
import com.clinic.c46.booking.billing.application.service.TransactionMapper;
import com.clinic.c46.booking.billing.application.service.TransactionViewReader;
import com.clinic.c46.booking.billing.application.port.out.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class TransactionQueryHandler {

    private final TransactionRepository transactionRepository;
    private final TransactionMapper transactionMapper;
    private final TransactionViewReader viewReader;


    @QueryHandler
    public Optional<TransactionDto> handle(GetTransactionByIdQuery query) {
        return transactionRepository.findById(query.transactionId())
                .map(transactionMapper::toDto);
    }

    @QueryHandler
    public Optional<TransactionStatusDto> handle(GetTransactionStatusQuery query) {
        return transactionRepository.findById(query.transactionId())
                .map(transactionMapper::toStatus);
    }

    @QueryHandler
    public Boolean handle(ExistsTransactionOfInvoiceQuery query) {
        return transactionRepository.existsByInvoiceId(query.invoiceId());
    }

    @QueryHandler
    public List<TransactionDto> handle(GetAllTransactionsQuery query) {
        return viewReader.findAll(query);
    }

}
