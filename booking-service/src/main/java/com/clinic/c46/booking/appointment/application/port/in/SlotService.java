package com.clinic.c46.booking.appointment.application.port.in;

import com.clinic.c46.booking.appointment.application.dto.CreateSlotInput;

import java.util.concurrent.CompletableFuture;

public interface SlotService {
    CompletableFuture<String> create(CreateSlotInput input);

    CompletableFuture<Void> update(String slotId, int maxQuantity);
}
