package com.clinic.c46.booking.billing.infrastructure.adapter.persistence.jpa.projector;

import com.clinic.c46.booking.contract.event.InvoiceCreatedEvent;
import com.clinic.c46.booking.billing.domain.aggregate.InvoiceStatus;
import com.clinic.c46.booking.contract.event.InvoicePaidEvent;
import com.clinic.c46.booking.billing.infrastructure.adapter.persistence.jpa.projection.InvoiceProjection;
import com.clinic.c46.booking.billing.application.port.out.InvoiceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Invoice projection is synchronous and builds the row from the event alone.
 *
 * <p>Finishing with {@code thenAccept(this::save)} lets Axon commit the token before the row is
 * written: a crash in between loses the invoice for good and the payment step hangs forever.
 */
class InvoiceProjectorTest {

    private static final String INVOICE_ID = "inv-1";
    private static final String MEDICAL_FORM_ID = "form-1";
    private static final String PATIENT_ID = "pat-1";

    private Map<String, InvoiceProjection> store;
    private InvoiceRepository repository;
    private InvoiceProjector projector;

    @BeforeEach
    void setUp() {
        store = new HashMap<>();
        repository = Mockito.mock(InvoiceRepository.class);

        when(repository.findById(anyString()))
                .thenAnswer(inv -> Optional.ofNullable(store.get(inv.getArgument(0, String.class))));
        when(repository.save(any(InvoiceProjection.class))).thenAnswer(inv -> {
            InvoiceProjection p = inv.getArgument(0, InvoiceProjection.class);
            store.put(p.getId(), p);
            return p;
        });

        projector = new InvoiceProjector(repository);
    }

    private static InvoiceCreatedEvent created(BigDecimal snapshotPrice, BigDecimal... packagePrices) {
        List<InvoiceCreatedEvent.PackageSnapshot> packages = new java.util.ArrayList<>();
        for (BigDecimal price : packagePrices) {
            int i = packages.size() + 1;
            packages.add(new InvoiceCreatedEvent.PackageSnapshot("pkg-" + i, "Goi " + i, price, 1));
        }
        return InvoiceCreatedEvent.builder()
                .invoiceId(INVOICE_ID)
                .medicalFormId(MEDICAL_FORM_ID)
                .snapshotPrice(snapshotPrice)
                .patientId(PATIENT_ID)
                .packages(packages)
                .build();
    }

    @Test
    @DisplayName("The projection is persisted before the handler returns")
    void savesTheProjectionBeforeReturning() {
        projector.on(created(BigDecimal.valueOf(500_000), BigDecimal.valueOf(300_000)));

        verify(repository).save(any(InvoiceProjection.class));
        assertThat(store).containsKey(INVOICE_ID);
    }

    @Test
    @DisplayName("With a snapshotPrice the total uses the price agreed at booking time")
    void usesSnapshotPriceWhenPresent() {
        projector.on(created(BigDecimal.valueOf(500_000), BigDecimal.valueOf(300_000)));

        InvoiceProjection saved = store.get(INVOICE_ID);
        assertThat(saved.getTotalAmount()).isEqualByComparingTo(BigDecimal.valueOf(500_000));
        assertThat(saved.getPatientId()).isEqualTo(PATIENT_ID);
        assertThat(saved.getStatus()).isEqualTo(InvoiceStatus.PENDING_PAYMENT);
        assertThat(saved.getMedicalPackages()).hasSize(1);
    }

    @Test
    @DisplayName("Without a snapshotPrice the total sums the package prices frozen in the event")
    void sumsThePackagePricesOfTheEvent() {
        projector.on(created(null, BigDecimal.valueOf(300_000), BigDecimal.valueOf(200_000)));

        assertThat(store.get(INVOICE_ID).getTotalAmount())
                .isEqualByComparingTo(BigDecimal.valueOf(500_000));
    }

    @Test
    @DisplayName("A negative snapshotPrice is ignored in favour of the package prices")
    void ignoresNegativeSnapshotPrice() {
        projector.on(created(BigDecimal.valueOf(-1), BigDecimal.valueOf(120_000)));

        assertThat(store.get(INVOICE_ID).getTotalAmount())
                .isEqualByComparingTo(BigDecimal.valueOf(120_000));
    }

    @Test
    @DisplayName("Replaying an event without a snapshot leaves the existing row alone")
    void keepsTheExistingRowForLegacyEvents() {
        when(repository.existsById(INVOICE_ID)).thenReturn(true);

        projector.on(new InvoiceCreatedEvent(INVOICE_ID, MEDICAL_FORM_ID, null, null, null));

        assertThat(store).isEmpty();
    }

    @Test
    @DisplayName("An event without a snapshot and no existing row fails instead of writing an invoice")
    void rejectsLegacyEventWithoutARow() {
        assertThatThrownBy(() -> projector.on(
                new InvoiceCreatedEvent(INVOICE_ID, MEDICAL_FORM_ID, null, null, null)))
                .isInstanceOf(IllegalStateException.class);

        assertThat(store).isEmpty();
    }

    // --- replay --------------------------------------------------------------

    @Test
    @DisplayName("Replay: reprocessing InvoiceCreatedEvent creates no duplicate row")
    void reprocessingTheSameEventIsIdempotent() {
        projector.on(created(BigDecimal.valueOf(500_000), BigDecimal.valueOf(300_000)));

        projector.on(created(BigDecimal.valueOf(500_000), BigDecimal.valueOf(300_000)));

        assertThat(store).hasSize(1);
        assertThat(store.get(INVOICE_ID).getTotalAmount())
                .isEqualByComparingTo(BigDecimal.valueOf(500_000));
    }

    @Test
    @DisplayName("InvoicePaidEvent chuyen trang thai view sang PAYED")
    void marksInvoiceAsPaid() {
        projector.on(created(BigDecimal.valueOf(500_000), BigDecimal.valueOf(300_000)));

        projector.on(InvoicePaidEvent.builder().invoiceId(INVOICE_ID).transactionId("tx-1").build());

        assertThat(store.get(INVOICE_ID).getStatus()).isEqualTo(InvoiceStatus.PAYED);
    }
}
