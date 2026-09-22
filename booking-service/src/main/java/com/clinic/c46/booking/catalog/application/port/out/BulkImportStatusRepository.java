package com.clinic.c46.booking.catalog.application.port.out;

import com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projection.BulkImportStatusView;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BulkImportStatusRepository extends JpaRepository<BulkImportStatusView, String> {
}
