package com.clinic.c46.booking.appointment.application.service;

import com.clinic.c46.booking.appointment.application.dto.AppointmentDetailsDto;
import com.clinic.c46.booking.appointment.domain.command.CreateAppointmentCommand;
import com.clinic.c46.booking.appointment.domain.command.LockSlotCommand;
import com.clinic.c46.booking.appointment.domain.command.UpdateAppointmentStateCommand;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

public interface BookingService {
    void lockSlot(LockSlotCommand command);

    CompletableFuture<Void> createAppointment(CreateAppointmentCommand command);

    CompletableFuture<Object> updateAppointmentState(UpdateAppointmentStateCommand command);

    CompletableFuture<Optional<AppointmentDetailsDto>> getAppointmentById(String appointmentId);

    void deleteAppointment(String appointmentId);

}
