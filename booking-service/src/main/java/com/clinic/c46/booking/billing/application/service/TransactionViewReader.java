package com.clinic.c46.booking.billing.application.service;

import com.clinic.c46.booking.billing.application.dto.TransactionDto;
import com.clinic.c46.booking.billing.application.port.out.TransactionRepository;
import com.clinic.c46.booking.billing.application.query.GetAllTransactionsQuery;
import com.clinic.c46.booking.billing.infrastructure.adapter.persistence.jpa.projection.TransactionProjection;
import com.clinic.c46.platform.starter.helper.SpecificationBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class TransactionViewReader {

    private final TransactionRepository transactionRepository;
    private final TransactionMapper transactionMapper;
    private final SpecificationBuilder specificationBuilder;

    public List<TransactionDto> findAll(GetAllTransactionsQuery query) {
        Specification<TransactionProjection> spec = Specification.allOf(
                        specificationBuilder.<TransactionProjection>fieldEquals("invoiceId", query.invoiceId()))
                .and(specificationBuilder.in("status", new ArrayList<>(query.statuses())))
                .and(specificationBuilder.notDeleted());

        return transactionRepository.findAll(spec).stream().map(transactionMapper::toDto).toList();
    }
}
