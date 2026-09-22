package com.clinic.c46.booking.appointment.application.service;

import com.clinic.c46.booking.appointment.application.port.in.SlotService;
import com.clinic.c46.booking.appointment.domain.command.CreateSlotCommand;
import com.clinic.c46.booking.appointment.domain.command.UpdateSlotMaxQuantityCommand;
import com.clinic.c46.booking.appointment.domain.query.ExistsMedicalPackageByIdQuery;
import com.clinic.c46.booking.appointment.domain.query.ExistsSlotByDateShiftPackageQuery;
import com.clinic.c46.booking.appointment.application.dto.CreateSlotInput;
import com.clinic.c46.platform.starter.exception.ResourceExistedException;
import com.clinic.c46.platform.starter.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
public class SlotServiceImpl implements SlotService {

    private final CommandGateway commandGateway;
    private final QueryGateway queryGateway;

    @Override
    public CompletableFuture<String> create(CreateSlotInput request) {
        String slotId = UUID.randomUUID().toString();

        // Check if medical package exists
        ExistsMedicalPackageByIdQuery medicalPackageQuery = ExistsMedicalPackageByIdQuery.builder()
                .medicalPackageId(request.medicalPackageId())
                .build();

        return queryGateway.query(medicalPackageQuery, ResponseTypes.instanceOf(Boolean.class))
                .thenCompose(medicalPackageExists -> {
                    if (Boolean.FALSE.equals(medicalPackageExists)) {
                        throw new ResourceNotFoundException("Gói khám");
                    }

                    // Check if slot already exists
                    ExistsSlotByDateShiftPackageQuery existsQuery = ExistsSlotByDateShiftPackageQuery.builder()
                            .date(request.date())
                            .shift(request.shift())
                            .medicalPackageId(request.medicalPackageId())
                            .build();

                    return queryGateway.query(existsQuery, ResponseTypes.instanceOf(Boolean.class))
                            .thenApply(slotExists -> {
                                if (Boolean.TRUE.equals(slotExists)) {
                                    throw new ResourceExistedException("Slot");
                                }
                                return slotId;
                            });
                })
                .thenCompose(id -> {
                    CreateSlotCommand command = CreateSlotCommand.builder()
                            .date(request.date())
                            .shift(request.shift())
                            .medicalPackageId(request.medicalPackageId())
                            .maxQuantity(request.maxQuantity())
                            .slotId(id)
                            .build();
                    return commandGateway.send(command).thenApply(v -> id);
                });
    }

    @Override
    public CompletableFuture<Void> update(String slotId, int maxQuantity) {
        UpdateSlotMaxQuantityCommand command = UpdateSlotMaxQuantityCommand.builder()
                .slotId(slotId)
                .maxQuantity(maxQuantity)
                .build();

        return commandGateway.send(command);
    }
}
