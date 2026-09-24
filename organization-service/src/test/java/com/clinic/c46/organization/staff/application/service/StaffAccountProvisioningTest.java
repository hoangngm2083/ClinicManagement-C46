package com.clinic.c46.organization.staff.application.service;

import com.clinic.c46.organization.auth.application.dto.CreateAccountInput;
import com.clinic.c46.organization.auth.application.port.in.AuthService;
import com.clinic.c46.organization.contract.enums.Role;
import com.clinic.c46.organization.staff.application.dto.CreateStaffInput;
import com.clinic.c46.organization.staff.application.port.out.StaffViewRepository;
import com.clinic.c46.organization.staff.domain.command.CreateStaffCommand;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mockito;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Where the password travels.
 *
 * <p>It goes only to {@link AuthService}, which hashes it into the account table. It is on no command and in no
 * event, so it can never reach the append-only event store.
 */
class StaffAccountProvisioningTest {

    private CommandGateway commandGateway;
    private StaffViewRepository staffViewRepository;
    private AuthService authService;
    private StaffServiceImpl service;

    @BeforeEach
    void setUp() {
        commandGateway = Mockito.mock(CommandGateway.class);
        staffViewRepository = Mockito.mock(StaffViewRepository.class);
        authService = Mockito.mock(AuthService.class);
        when(staffViewRepository.existsByEmail(anyString())).thenReturn(false);
        when(commandGateway.send(any())).thenReturn(CompletableFuture.completedFuture(null));

        service = new StaffServiceImpl(commandGateway, staffViewRepository, authService);
    }

    private static CreateStaffInput request() {
        return new CreateStaffInput("Nguyen Van A", "a@example.com", "0900000000",
                "Bac si noi tong quat", null, 0, "chu-ky", "dept-1", "MatKhau@123");
    }

    @Test
    @DisplayName("The password reaches only the account service, never a command that could be stored")
    void passwordOnlyTravelsToTheAccountService() {
        service.createStaff(request()).join();

        ArgumentCaptor<CreateStaffCommand> staffCaptor = ArgumentCaptor.forClass(CreateStaffCommand.class);
        verify(commandGateway).send(staffCaptor.capture());
        ArgumentCaptor<CreateAccountInput> accountCaptor = ArgumentCaptor.forClass(CreateAccountInput.class);
        verify(authService).registerAccount(accountCaptor.capture());

        assertThat(staffCaptor.getValue().toString())
                .as("the password must not appear on the path leading to the event store")
                .doesNotContain("MatKhau@123");
        assertThat(accountCaptor.getValue().password()).isEqualTo("MatKhau@123");
    }

    @Test
    @DisplayName("Staff is created first, account second")
    void createsStaffBeforeAccount() {
        service.createStaff(request()).join();

        InOrder order = Mockito.inOrder(commandGateway, authService);
        order.verify(commandGateway).send(any(CreateStaffCommand.class));
        order.verify(authService).registerAccount(any(CreateAccountInput.class));
    }

    @Test
    @DisplayName("A failed staff creation leaves no orphan account")
    void doesNotCreateAnAccountWhenStaffCreationFails() {
        when(commandGateway.send(any(CreateStaffCommand.class)))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("db loi")));

        assertThat(catchThrowable(() -> service.createStaff(request()).join())).isNotNull();

        verify(authService, never()).registerAccount(any());
    }

    @Test
    @DisplayName("The account is linked to the staff member it belongs to, and its login name is their email")
    void accountIsLinkedToTheStaffMember() {
        String staffId = service.createStaff(request()).join();

        ArgumentCaptor<CreateAccountInput> captor = ArgumentCaptor.forClass(CreateAccountInput.class);
        verify(authService).registerAccount(captor.capture());

        assertThat(captor.getValue().staffId()).isEqualTo(staffId);
        assertThat(captor.getValue().accountName()).isEqualTo("a@example.com");
    }

    @Test
    @DisplayName("The role travels with the staff member, never with the account")
    void theRoleBelongsToTheStaffRecord() {
        service.createStaff(request()).join();

        ArgumentCaptor<CreateStaffCommand> staffCaptor = ArgumentCaptor.forClass(CreateStaffCommand.class);
        verify(commandGateway).send(staffCaptor.capture());
        assertThat(staffCaptor.getValue().role()).isEqualTo(Role.DOCTOR);

        assertThat(CreateAccountInput.class.getDeclaredFields())
                .noneMatch(field -> "role".equals(field.getName()));
    }

    @Test
    @DisplayName("Duplicate email is rejected up front, no command is sent")
    void rejectsDuplicateEmail() {
        when(staffViewRepository.existsByEmail(anyString())).thenReturn(true);

        assertThat(catchThrowable(() -> service.createStaff(request()))).isNotNull();
        verify(commandGateway, never()).send(any());
        verify(authService, never()).registerAccount(any());
    }

    private static Throwable catchThrowable(Runnable runnable) {
        try {
            runnable.run();
            return null;
        } catch (Throwable t) {
            return t;
        }
    }
}
