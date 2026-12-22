package com.clinic.c46.booking.billing.application.policy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.clinic.c46.booking.billing.application.service.PackageSnapshots;
import com.clinic.c46.booking.billing.domain.command.IssueInvoiceCommand;
import com.clinic.c46.booking.contract.event.InvoiceCreatedEvent.PackageSnapshot;
import com.clinic.c46.clinical.contract.event.MedicalFormBillingRequestedEvent;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class MedicalFormBillingPolicyTest {

    private static final String MEDICAL_FORM_ID = "form-1";
    private static final String INVOICE_ID = "invoice-1";
    private static final BigDecimal SNAPSHOT_PRICE = BigDecimal.valueOf(500_000);

    private static final List<PackageSnapshot> PACKAGES =
            List.of(new PackageSnapshot("pkg-1", "Goi 1", BigDecimal.valueOf(300_000), 1));

    private CommandGateway commandGateway;
    private MedicalFormBillingPolicy policy;

    @BeforeEach
    void setUp() {
        commandGateway = mock(CommandGateway.class);
        PackageSnapshots snapshots = mock(PackageSnapshots.class);
        when(snapshots.of(Set.of("pkg-1"))).thenReturn(PACKAGES);
        policy = new MedicalFormBillingPolicy(commandGateway, snapshots);
    }

    private static MedicalFormBillingRequestedEvent requested() {
        return MedicalFormBillingRequestedEvent.builder()
                .medicalFormId(MEDICAL_FORM_ID).invoiceId(INVOICE_ID).snapshotPrice(SNAPSHOT_PRICE)
                .patientId("pat-1").packageIds(Set.of("pkg-1")).build();
    }

    /**
     * The id has to be the one the medical form already carries, not a fresh or derived one: the payment queue
     * looks the invoice up by {@code MedicalFormView.invoiceId}, and a different id leaves it with nothing.
     */
    @Test
    @DisplayName("Dispatches an internal IssueInvoiceCommand targeting the invoiceId carried by the request")
    void dispatchesTheInternalCommandWithTheRequestedId() {
        policy.on(requested());

        ArgumentCaptor<IssueInvoiceCommand> captor = ArgumentCaptor.forClass(IssueInvoiceCommand.class);
        verify(commandGateway).sendAndWait(captor.capture(), anyLong(), any(TimeUnit.class));
        assertThat(captor.getValue())
                .isEqualTo(IssueInvoiceCommand.builder()
                        .invoiceId(INVOICE_ID).medicalFormId(MEDICAL_FORM_ID).snapshotPrice(SNAPSHOT_PRICE)
                        .patientId("pat-1").packages(PACKAGES)
                        .build());
    }

    /**
     * Nothing is caught here: the duplicate is absorbed by {@code InvoiceAggregate}, which is the only place that
     * can tell a duplicate from a real failure - see {@code InvoiceAggregateTest}.
     */
    @Test
    @DisplayName("A redelivered request sends the same command again, aimed at the same aggregate")
    void redeliveredRequestTargetsTheSameAggregate() {
        policy.on(requested());
        policy.on(requested());

        ArgumentCaptor<IssueInvoiceCommand> captor = ArgumentCaptor.forClass(IssueInvoiceCommand.class);
        verify(commandGateway, times(2)).sendAndWait(captor.capture(), anyLong(), any(TimeUnit.class));
        assertThat(captor.getAllValues()).extracting(IssueInvoiceCommand::invoiceId)
                .containsExactly(INVOICE_ID, INVOICE_ID);
    }
}
