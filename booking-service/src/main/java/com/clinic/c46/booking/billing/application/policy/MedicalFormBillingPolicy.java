package com.clinic.c46.booking.billing.application.policy;

import com.clinic.c46.booking.billing.domain.command.IssueInvoiceCommand;
import com.clinic.c46.clinical.contract.event.MedicalFormBillingRequestedEvent;
import java.util.concurrent.TimeUnit;
import com.clinic.c46.booking.billing.application.service.PackageSnapshots;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

/**
 * Reacts to clinical's {@link MedicalFormBillingRequestedEvent} with an internal command targeting
 * {@code InvoiceAggregate}. No duplicate handling here on purpose: {@code invoiceId} comes from the event, so a
 * redelivery targets the same aggregate and {@code InvoiceAggregate} ignores the second command. Catching an
 * exception instead would not work - a failure inside a command handler reaches this thread as a
 * {@code CommandExecutionException}, never as the store-level exception it started as.
 *
 * <p>The send is bounded: this group runs on one thread, and an unbounded {@code sendAndWait} would hold it (and
 * its transaction) for as long as Axon Server stays silent.
 *
 * <p>This processing group is new, but so is {@link MedicalFormBillingRequestedEvent}: at the point this ships
 * there is no prior history of it in the store, so an ordinary tail token has nothing to replay.
 */
@Component
@RequiredArgsConstructor
@Slf4j
@ProcessingGroup("booking-medical-form-billing-policy")
public class MedicalFormBillingPolicy {

    private static final long COMMAND_TIMEOUT_SECONDS = 30;

    private final CommandGateway commandGateway;
    private final PackageSnapshots packageSnapshots;

    @EventHandler
    public void on(MedicalFormBillingRequestedEvent event) {
        commandGateway.sendAndWait(IssueInvoiceCommand.builder()
                .invoiceId(event.invoiceId())
                .medicalFormId(event.medicalFormId())
                .snapshotPrice(event.snapshotPrice())
                .patientId(event.patientId())
                .packages(packageSnapshots.of(event.packageIds()))
                .build(), COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        log.info("[MedicalFormBillingPolicy] Issued invoice {} for medical form {}",
                event.invoiceId(), event.medicalFormId());
    }
}
