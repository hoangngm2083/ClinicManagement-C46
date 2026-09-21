package com.clinic.c46.booking.appointment.domain.event;

import lombok.Builder;

@Builder
public record SlotMaxQuantityUpdatedEvent(
        String slotId,
        int oldMaxQuantity,
        int newMaxQuantity) {
}
