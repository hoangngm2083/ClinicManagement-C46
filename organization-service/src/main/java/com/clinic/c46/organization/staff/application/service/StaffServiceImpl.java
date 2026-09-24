package com.clinic.c46.organization.staff.application.service;


import com.clinic.c46.organization.staff.application.port.in.StaffService;
import com.clinic.c46.organization.auth.application.dto.CreateAccountInput;
import com.clinic.c46.organization.auth.application.port.in.AuthService;
import com.clinic.c46.organization.staff.application.dto.CreateStaffInput;
import com.clinic.c46.organization.staff.application.dto.UpdateStaffInput;
import com.clinic.c46.organization.staff.application.port.out.StaffViewRepository;
import com.clinic.c46.organization.staff.domain.command.CreateStaffCommand;
import com.clinic.c46.organization.staff.domain.command.DeleteStaffCommand;
import com.clinic.c46.organization.staff.domain.command.RequestDayOffCommand;
import com.clinic.c46.organization.staff.domain.command.UpdateStaffInfoCommand;
import com.clinic.c46.organization.contract.enums.Role;
import com.clinic.c46.organization.staff.domain.valueObject.DayOff;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
public class StaffServiceImpl implements StaffService {

    private final CommandGateway commandGateway;
    private final StaffViewRepository staffViewRepository;
    private final AuthService authService;

    /**
     * Creates a staff member and their login account.
     *
     * <p>The email is both the staff identity and the login name, so one uniqueness check covers both and it is made
     * before anything is written - otherwise a duplicate would surface only after the staff record already exists.
     *
     * <p>The password goes straight to {@link AuthService}, which hands it to an aggregate that hashes it; it is on no
     * command of this area and in no event.
     *
     * <p>Order matters: staff first (we need a real staffId), account second, so a failed staff creation leaves no
     * orphan account.
     */
    @Override
    public CompletableFuture<String> createStaff(CreateStaffInput request) {
        // Bổ sung check department

        if (staffViewRepository.existsByEmail(request.email())) {
            throw new IllegalArgumentException("Email already exists");
        }

        String staffId = UUID.randomUUID()
                .toString();

        CreateStaffCommand command = new CreateStaffCommand(staffId, request.name(), request.email(), request.phone(),
                request.description(), request.image(), Role.findByCode(request.role()), request.eSignature(),
                request.departmentId());

        return commandGateway.send(command)
                .thenApply(result -> {
                    authService.registerAccount(
                            new CreateAccountInput(request.email(), request.password(), staffId));
                    return staffId;
                });
    }

    @Override
    public CompletableFuture<Void> updateStaff(String staffId, UpdateStaffInput request) {
        // Validate...
        UpdateStaffInfoCommand command = new UpdateStaffInfoCommand(staffId, request.name(), request.phone(),
                request.description(), request.image(), Role.findByCode(request.role()), request.eSignature(),
                request.departmentId());

        return commandGateway.send(command);
    }

    @Override
    public CompletableFuture<Void> requestDayOff(String staffId, Set<DayOff> dayOffs) {

        if (!staffViewRepository.existsById(staffId)) {
            throw new EntityNotFoundException("Staff id [" + staffId + "] not found");
        }

        RequestDayOffCommand command = new RequestDayOffCommand(staffId, Set.copyOf(dayOffs));
        return commandGateway.send(command);
    }

    @Override
    public CompletableFuture<Void> deleteStaff(String staffId) {
        DeleteStaffCommand command = new DeleteStaffCommand(staffId);
        return commandGateway.send(command);
    }
}
