package com.clinic.c46.booking.billing.infrastructure.adapter.persistence.projector;

import com.clinic.c46.clinical.contract.dto.MedicalFormDto;
import com.clinic.c46.booking.contract.dto.MedicalPackageDTO;
import com.clinic.c46.booking.contract.event.InvoiceCreatedEvent;
import com.clinic.c46.platform.starter.exception.ResourceNotFoundException;
import com.clinic.c46.booking.billing.domain.aggregate.InvoiceStatus;
import com.clinic.c46.booking.billing.domain.event.InvoicePaidEvent;
import com.clinic.c46.booking.billing.infrastructure.adapter.persistence.projection.InvoiceProjection;
import com.clinic.c46.booking.billing.infrastructure.adapter.persistence.repository.InvoiceRepository;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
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
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Invoice projection must be synchronous and must not swallow errors.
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
    private QueryGateway queryGateway;
    private InvoiceProjector projector;

    @BeforeEach
    void setUp() {
        store = new HashMap<>();
        repository = Mockito.mock(InvoiceRepository.class);
        queryGateway = Mockito.mock(QueryGateway.class);

        when(repository.findById(anyString()))
                .thenAnswer(inv -> Optional.ofNullable(store.get(inv.getArgument(0, String.class))));
        when(repository.save(any(InvoiceProjection.class))).thenAnswer(inv -> {
            InvoiceProjection p = inv.getArgument(0, InvoiceProjection.class);
            store.put(p.getId(), p);
            return p;
        });

        projector = new InvoiceProjector(repository, queryGateway);
    }

    private void givenMedicalFormAndPackages(BigDecimal... packagePrices) {
        MedicalFormDto form = new MedicalFormDto(MEDICAL_FORM_ID, PATIENT_ID, "CREATED",
                "exam-1", INVOICE_ID, Set.of("pkg-1"));

        List<MedicalPackageDTO> packages = new java.util.ArrayList<>();
        int i = 1;
        for (BigDecimal price : packagePrices) {
            packages.add(MedicalPackageDTO.builder()
                    .medicalPackageId("pkg-" + i).name("Goi " + i).description("d")
                    .price(price).priceVersion(1).image("img").build());
            i++;
        }

        when(queryGateway.query(any(Object.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(Optional.of(form)))
                .thenReturn(CompletableFuture.completedFuture(packages));
    }

    private static InvoiceCreatedEvent created(BigDecimal snapshotPrice) {
        return InvoiceCreatedEvent.builder()
                .invoiceId(INVOICE_ID)
                .medicalFormId(MEDICAL_FORM_ID)
                .snapshotPrice(snapshotPrice)
                .build();
    }

    // --- C2: dong bo ---------------------------------------------------------

    @Test
    @DisplayName("C2: the handler MUST persist the projection before returning (same UnitOfWork)")
    void savesTheProjectionBeforeReturning() {
        givenMedicalFormAndPackages(BigDecimal.valueOf(300_000));

        projector.on(created(BigDecimal.valueOf(500_000)));

        // no sleep, no await: if the handler were still async this would be empty
        verify(repository).save(any(InvoiceProjection.class));
        assertThat(store).containsKey(INVOICE_ID);
    }

    @Test
    @DisplayName("C2: missing medical form MUST throw so Axon can retry or use the DLQ")
    void propagatesFailureInsteadOfSwallowingIt() {
        when(queryGateway.query(any(Object.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(Optional.empty()));

        assertThatThrownBy(() -> projector.on(created(BigDecimal.valueOf(500_000))))
                .as("swallowing here loses the invoice with nobody noticing")
                .isInstanceOf(ResourceNotFoundException.class);

        verify(repository, never()).save(any(InvoiceProjection.class));
        assertThat(store).isEmpty();
    }

    @Test
    @DisplayName("C2: infrastructure query failures must throw too, never fail silently")
    void propagatesInfrastructureFailures() {
        when(queryGateway.query(any(Object.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("query bus down")));

        assertThatThrownBy(() -> projector.on(created(null)))
                .isInstanceOf(Exception.class);

        verify(repository, never()).save(any(InvoiceProjection.class));
    }

    // --- tinh tien -----------------------------------------------------------

    @Test
    @DisplayName("With a snapshotPrice the total uses the price agreed at booking time")
    void usesSnapshotPriceWhenPresent() {
        givenMedicalFormAndPackages(BigDecimal.valueOf(300_000));

        projector.on(created(BigDecimal.valueOf(500_000)));

        InvoiceProjection saved = store.get(INVOICE_ID);
        assertThat(saved.getTotalAmount()).isEqualByComparingTo(BigDecimal.valueOf(500_000));
        assertThat(saved.getPatientId()).isEqualTo(PATIENT_ID);
        assertThat(saved.getStatus()).isEqualTo(InvoiceStatus.PENDING_PAYMENT);
        assertThat(saved.getMedicalPackages()).hasSize(1);
    }

    @Test
    @DisplayName("Without a snapshotPrice it sums the current package prices")
    void fallsBackToCurrentPackagePrices() {
        givenMedicalFormAndPackages(BigDecimal.valueOf(300_000), BigDecimal.valueOf(200_000));

        projector.on(created(null));

        assertThat(store.get(INVOICE_ID).getTotalAmount())
                .isEqualByComparingTo(BigDecimal.valueOf(500_000));
    }

    @Test
    @DisplayName("a negative snapshotPrice is invalid and falls back to current prices")
    void ignoresNegativeSnapshotPrice() {
        givenMedicalFormAndPackages(BigDecimal.valueOf(120_000));

        projector.on(created(BigDecimal.valueOf(-1)));

        assertThat(store.get(INVOICE_ID).getTotalAmount())
                .isEqualByComparingTo(BigDecimal.valueOf(120_000));
    }

    // --- replay --------------------------------------------------------------

    @Test
    @DisplayName("Replay: reprocessing InvoiceCreatedEvent creates no duplicate row")
    void reprocessingTheSameEventIsIdempotent() {
        givenMedicalFormAndPackages(BigDecimal.valueOf(300_000));
        projector.on(created(BigDecimal.valueOf(500_000)));

        givenMedicalFormAndPackages(BigDecimal.valueOf(300_000));
        projector.on(created(BigDecimal.valueOf(500_000)));

        assertThat(store).hasSize(1);
        assertThat(store.get(INVOICE_ID).getTotalAmount())
                .isEqualByComparingTo(BigDecimal.valueOf(500_000));
    }

    @Test
    @DisplayName("InvoicePaidEvent chuyen trang thai view sang PAYED")
    void marksInvoiceAsPaid() {
        givenMedicalFormAndPackages(BigDecimal.valueOf(300_000));
        projector.on(created(BigDecimal.valueOf(500_000)));

        projector.on(InvoicePaidEvent.builder().invoiceId(INVOICE_ID).transactionId("tx-1").build());

        assertThat(store.get(INVOICE_ID).getStatus()).isEqualTo(InvoiceStatus.PAYED);
    }
}
