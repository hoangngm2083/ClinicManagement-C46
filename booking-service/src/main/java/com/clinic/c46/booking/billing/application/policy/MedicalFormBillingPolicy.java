package com.clinic.c46.booking.billing.application.policy;

import com.clinic.c46.booking.billing.domain.command.IssueInvoiceCommand;
import com.clinic.c46.clinical.contract.event.MedicalFormBillingRequestedEvent;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.modelling.command.ConcurrencyException;
import org.springframework.stereotype.Component;

/**
 * Reacts to clinical's {@link MedicalFormBillingRequestedEvent} with an internal command targeting
 * {@code InvoiceAggregate}. {@code invoiceId} is derived from {@code medicalFormId} rather than random, so a
 * redelivered event targets the same aggregate; Axon Server rejects the second append with error code
 * INVALID_EVENT_SEQUENCE or CONCURRENCY_EXCEPTION, which {@code AxonServerCommandBus} surfaces as
 * {@link ConcurrencyException} (see {@code ErrorCode} in axon-server-connector) instead of billing the form
 * twice - caught here so the event is not parked in the dead-letter queue over a duplicate we already handled.
 *
 * <p>This processing group is new, but so is {@link MedicalFormBillingRequestedEvent}: at the point this ships
 * there is no prior history of it in the store, so an ordinary tail token has nothing to replay.
 */
@Component
@RequiredArgsConstructor
@Slf4j
@ProcessingGroup("booking-medical-form-billing-policy")
public class MedicalFormBillingPolicy {

    private final CommandGateway commandGateway;

    @EventHandler
    public void on(MedicalFormBillingRequestedEvent event) {
        String invoiceId = UUID.nameUUIDFromBytes(
                        ("invoice:" + event.medicalFormId()).getBytes(StandardCharsets.UTF_8))
                .toString();
        try {
            commandGateway.sendAndWait(IssueInvoiceCommand.builder()
                    .invoiceId(invoiceId)
                    .medicalFormId(event.medicalFormId())
                    .snapshotPrice(event.snapshotPrice())
                    .build());
        } catch (ConcurrencyException e) {
            log.info("Invoice for medical form {} already issued, ignoring redelivered request",
                    event.medicalFormId());
        }
    }
}
