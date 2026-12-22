package com.clinic.c46.booking.appointment.application.service;

import com.clinic.c46.booking.appointment.application.port.in.BookingService;
import com.clinic.c46.booking.appointment.application.port.out.AppointmentViewRepository;
import com.clinic.c46.booking.appointment.domain.command.CreateAppointmentCommand;
import com.clinic.c46.booking.appointment.domain.command.DeleteAppointmentCommand;
import com.clinic.c46.booking.appointment.domain.command.LockSlotCommand;
import com.clinic.c46.booking.appointment.domain.command.UpdateAppointmentStateCommand;
import com.clinic.c46.booking.appointment.domain.query.ExistsBySlotIdQuery;
import com.clinic.c46.platform.starter.exception.ResourceNotFoundException;
import com.clinic.c46.booking.patient.application.port.in.PatientReadService;
import lombok.RequiredArgsConstructor;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
public class BookingServiceImpl implements BookingService {

    private final CommandGateway commandGateway;

    private final QueryGateway queryGateway;
    private final AppointmentViewRepository appointmentViewRepository;
    private final PatientReadService patientReadService;


    @Override
    public void lockSlot(LockSlotCommand cmd) {
        commandGateway.send(cmd);
    }

    @Override
    public CompletableFuture<String> createAppointment(String patientId, String slotId) {
        String appointmentId = UUID.randomUUID().toString();

        CompletableFuture<Void> patientCheck = CompletableFuture.completedFuture(patientReadService.exists(patientId))
                .thenAccept((isExists) -> {
                    if (isExists.equals(Boolean.FALSE)) {
                        throw new ResourceNotFoundException("Bệnh nhân");
                    }
                });

        CompletableFuture<Void> slotCheck = queryGateway.query(new ExistsBySlotIdQuery(slotId),
                        ResponseTypes.instanceOf(Boolean.class))
                .thenAccept((isExists) -> {
                    if (isExists.equals(Boolean.FALSE)) {
                        throw new IllegalArgumentException("Suất khám");
                    }
                });

        return patientCheck.thenCombine(slotCheck, (a, b) -> null)
                .thenCompose(v -> commandGateway.send(CreateAppointmentCommand.builder()
                        .appointmentId(appointmentId)
                        .patientId(patientId)
                        .slotId(slotId)
                        .build()))
                .thenApply(r -> appointmentId);
    }

    @Override
    public CompletableFuture<Object> updateAppointmentState(UpdateAppointmentStateCommand cmd) {
        return commandGateway.send(cmd);
    }

    @Override
    public void deleteAppointment(String appointmentId) {
        // DELETE stays idempotent (204 for an unknown id); whether the delete is allowed is still the aggregate's call
        if (appointmentViewRepository.existsById(appointmentId)) {
            commandGateway.sendAndWait(new DeleteAppointmentCommand(appointmentId));
        }
    }

}


