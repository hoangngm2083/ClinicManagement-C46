package com.clinic.c46.identity.staff.application.service;


import com.clinic.c46.identity.auth.domain.command.CreateAccountCommand;
import com.clinic.c46.identity.staff.application.dto.CreateStaffRequest;
import com.clinic.c46.identity.staff.application.dto.RequestDayOffsRequest;
import com.clinic.c46.identity.staff.application.dto.UpdateStaffRequest;
import com.clinic.c46.identity.staff.application.repository.StaffViewRepository;
import com.clinic.c46.identity.staff.domain.command.CreateStaffCommand;
import com.clinic.c46.identity.staff.domain.command.DeleteStaffCommand;
import com.clinic.c46.identity.staff.domain.command.RequestDayOffCommand;
import com.clinic.c46.identity.staff.domain.command.UpdateStaffInfoCommand;
import com.clinic.c46.identity.staff.domain.enums.Role;
import com.clinic.c46.identity.staff.domain.valueObject.DayOff;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StaffServiceImpl implements StaffService {

    private final CommandGateway commandGateway;
    private final StaffViewRepository staffViewRepository;

    /**
     * Creates a staff member and their login account.
     *
     * <p>The password travels only in {@link CreateAccountCommand} sent straight to AuthService.
     * Axon does not store commands, so the secret never reaches the event store.
     *
     * <p>Order matters: staff first (we need a real staffId), account second, so a failed staff
     * creation leaves no orphan account.
     */
    @Override
    public CompletableFuture<String> createStaff(CreateStaffRequest request) {
        // Bổ sung check department

        if (staffViewRepository.existsByEmail(request.email())) {
            throw new IllegalArgumentException("Email already exists");
        }

        String staffId = UUID.randomUUID()
                .toString();
        Role role = Role.findByCode(request.role());

        CreateStaffCommand command = new CreateStaffCommand(staffId, request.name(), request.email(), request.phone(),
                request.description(), request.image(), role, request.eSignature(),
                request.departmentId(), request.accountName());

        return commandGateway.send(command)
                .thenCompose(result -> commandGateway.send(CreateAccountCommand.builder()
                        .accountId(UUID.randomUUID().toString())
                        .accountName(request.accountName())
                        .password(request.password())
                        .staffId(staffId)
                        .role(role.name())
                        .build()))
                .thenApply(result -> staffId);
    }

    @Override
    public CompletableFuture<Void> updateStaff(String staffId, UpdateStaffRequest request) {
        // Validate...
        UpdateStaffInfoCommand command = new UpdateStaffInfoCommand(staffId, request.name(), request.phone(),
                request.description(), request.image(), Role.findByCode(request.role()), request.eSignature(),
                request.departmentId());

        return commandGateway.send(command);
    }

    @Override
    public CompletableFuture<Void> requestDayOff(String staffId, RequestDayOffsRequest request) {

        if (!staffViewRepository.existsById(staffId)) {
            throw new EntityNotFoundException("Staff id [" + staffId + "] not found");
        }

        RequestDayOffCommand command = new RequestDayOffCommand(staffId, Set.copyOf(request.dayOffs()
                .stream()
                .map(req -> new DayOff(req.date(), req.shift(), req.reason()))
                .collect(Collectors.toSet())));
        return commandGateway.send(command);
    }

    @Override
    public CompletableFuture<Void> deleteStaff(String staffId) {
        DeleteStaffCommand command = new DeleteStaffCommand(staffId);
        return commandGateway.send(command);
    }
}
