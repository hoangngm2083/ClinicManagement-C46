package com.clinic.c46.booking.catalog.infrastructure.adapter.axon.query;

import com.clinic.c46.booking.catalog.application.port.out.BulkImportStatusRepository;
import com.clinic.c46.booking.catalog.domain.query.GetBulkImportStatusQuery;
import com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projection.BulkImportStatusView;
import lombok.RequiredArgsConstructor;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class BulkImportStatusQueryHandler {

    private final BulkImportStatusRepository repository;

    @QueryHandler
    public BulkImportStatusView handle(GetBulkImportStatusQuery query) {
        return repository.findById(query.bulkId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Bulk import status not found for bulkId: " + query.bulkId()));
    }
}
