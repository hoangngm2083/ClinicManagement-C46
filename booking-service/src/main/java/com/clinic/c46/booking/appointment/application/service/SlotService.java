package com.clinic.c46.booking.appointment.application.service;

import com.clinic.c46.booking.appointment.infrastructure.adapter.in.web.dto.CreateSlotRequest;
import com.clinic.c46.booking.appointment.infrastructure.adapter.in.web.dto.UpdateSlotMaxQuantityRequest;

import java.util.concurrent.CompletableFuture;

public interface SlotService {
    CompletableFuture<String> create(CreateSlotRequest request);

    CompletableFuture<Void> update(String slotId, UpdateSlotMaxQuantityRequest request);
}
