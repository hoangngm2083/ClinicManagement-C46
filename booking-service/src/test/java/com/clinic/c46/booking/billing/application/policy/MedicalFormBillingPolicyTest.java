package com.clinic.c46.booking.billing.application.policy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.clinic.c46.booking.billing.domain.command.IssueInvoiceCommand;
import com.clinic.c46.clinical.contract.event.MedicalFormBillingRequestedEvent;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.modelling.command.ConcurrencyException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class MedicalFormBillingPolicyTest {

    private static final String MEDICAL_FORM_ID = "form-1";
    private static final BigDecimal SNAPSHOT_PRICE = BigDecimal.valueOf(500_000);

    private CommandGateway commandGateway;
    private MedicalFormBillingPolicy policy;

    @BeforeEach
    void setUp() {
        commandGateway = mock(CommandGateway.class);
        policy = new MedicalFormBillingPolicy(commandGateway);
    }

    private static MedicalFormBillingRequestedEvent requested() {
        return MedicalFormBillingRequestedEvent.builder()
                .medicalFormId(MEDICAL_FORM_ID).snapshotPrice(SNAPSHOT_PRICE).build();
    }

    @Test
    @DisplayName("Dispatches an internal IssueInvoiceCommand with an id derived from medicalFormId")
    void dispatchesTheInternalCommandWithADeterministicId() {
        policy.on(requested());

        String expectedInvoiceId = UUID.nameUUIDFromBytes(
                        ("invoice:" + MEDICAL_FORM_ID).getBytes(StandardCharsets.UTF_8))
                .toString();
        ArgumentCaptor<IssueInvoiceCommand> captor = ArgumentCaptor.forClass(IssueInvoiceCommand.class);
        verify(commandGateway).sendAndWait(captor.capture());
        assertThat(captor.getValue())
                .isEqualTo(IssueInvoiceCommand.builder()
                        .invoiceId(expectedInvoiceId).medicalFormId(MEDICAL_FORM_ID).snapshotPrice(SNAPSHOT_PRICE)
                        .build());
    }

    @Test
    @DisplayName("A redelivered request is retried against the aggregate, and the collision is swallowed")
    void redeliveredRequestIsIdempotent() {
        when(commandGateway.sendAndWait(any()))
                .thenReturn(null)
                .thenThrow(new ConcurrencyException("already issued"));

        policy.on(requested());
        assertThatCode(() -> policy.on(requested())).doesNotThrowAnyException();

        verify(commandGateway, times(2)).sendAndWait(any());
    }
}
