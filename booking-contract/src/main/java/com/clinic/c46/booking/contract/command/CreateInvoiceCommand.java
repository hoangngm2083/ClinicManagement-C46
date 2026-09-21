package com.clinic.c46.booking.contract.command;

// TODO(step3): replace with policy on event

import lombok.Builder;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.math.BigDecimal;

@Builder
public record CreateInvoiceCommand(@TargetAggregateIdentifier String invoiceId, String medicalFormId, BigDecimal snapshotPrice) {
}
