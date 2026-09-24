package com.clinic.c46.clinical.contract.event;

import java.math.BigDecimal;
import lombok.Builder;

@Builder
public record MedicalFormBillingRequestedEvent(String medicalFormId, BigDecimal snapshotPrice) {
}
