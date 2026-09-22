package com.clinic.c46.booking.appointment.application.port.in;

import com.clinic.c46.booking.appointment.domain.command.LockSlotCommand;
import com.clinic.c46.booking.appointment.domain.command.UpdateAppointmentStateCommand;

import java.util.concurrent.CompletableFuture;

public interface BookingService {
    void lockSlot(LockSlotCommand command);

    CompletableFuture<String> createAppointment(String patientId, String slotId);

    CompletableFuture<Object> updateAppointmentState(UpdateAppointmentStateCommand command);

    void deleteAppointment(String appointmentId);

}
