package com.clinic.c46.booking.billing.application.port.out;

import com.clinic.c46.booking.billing.infrastructure.adapter.persistence.jpa.projection.InvoiceProjection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface InvoiceRepository extends JpaRepository<InvoiceProjection, String> {
}
