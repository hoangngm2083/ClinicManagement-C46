package com.clinic.c46.identity.staff.application.service;

import com.clinic.c46.identity.auth.domain.command.CreateAccountCommand;
import com.clinic.c46.identity.staff.application.dto.CreateStaffRequest;
import com.clinic.c46.identity.staff.application.repository.StaffViewRepository;
import com.clinic.c46.identity.staff.domain.command.CreateStaffCommand;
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
 * <p>It must ride only on {@link CreateAccountCommand}; Axon does not store commands, so the secret
 * never reaches the append-only event store.
 */
class StaffAccountProvisioningTest {

    private CommandGateway commandGateway;
    private StaffViewRepository staffViewRepository;
    private StaffServiceImpl service;

    @BeforeEach
    void setUp() {
        commandGateway = Mockito.mock(CommandGateway.class);
        staffViewRepository = Mockito.mock(StaffViewRepository.class);
        when(staffViewRepository.existsByEmail(anyString())).thenReturn(false);
        when(commandGateway.send(any())).thenReturn(CompletableFuture.completedFuture(null));

        service = new StaffServiceImpl(commandGateway, staffViewRepository);
    }

    private static CreateStaffRequest request() {
        return new CreateStaffRequest("Nguyen Van A", "a@example.com", "0900000000",
                "Bac si noi tong quat", null, 0, "chu-ky", "dept-1", "bsa", "MatKhau@123");
    }

    @Test
    @DisplayName("C8: the password lives ONLY in CreateAccountCommand, never in CreateStaffCommand")
    void passwordOnlyTravelsInTheAccountCommand() {
        service.createStaff(request()).join();

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(commandGateway, Mockito.atLeast(2)).send(captor.capture());

        CreateStaffCommand staffCommand = captor.getAllValues().stream()
                .filter(CreateStaffCommand.class::isInstance).map(CreateStaffCommand.class::cast)
                .findFirst().orElseThrow();
        CreateAccountCommand accountCommand = captor.getAllValues().stream()
                .filter(CreateAccountCommand.class::isInstance).map(CreateAccountCommand.class::cast)
                .findFirst().orElseThrow();

        assertThat(staffCommand.toString())
                .as("the password must not appear on the path leading to the event store")
                .doesNotContain("MatKhau@123");
        assertThat(accountCommand.getPassword()).isEqualTo("MatKhau@123");
    }

    @Test
    @DisplayName("C8: staff is created FIRST, account SECOND")
    void createsStaffBeforeAccount() {
        service.createStaff(request()).join();

        InOrder order = Mockito.inOrder(commandGateway);
        order.verify(commandGateway).send(any(CreateStaffCommand.class));
        order.verify(commandGateway).send(any(CreateAccountCommand.class));
    }

    @Test
    @DisplayName("C8: staff creation fails -> no orphan account is created")
    void doesNotCreateAnAccountWhenStaffCreationFails() {
        when(commandGateway.send(any(CreateStaffCommand.class)))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("db loi")));

        assertThat(catchThrowable(() -> service.createStaff(request()).join())).isNotNull();

        verify(commandGateway, never()).send(any(CreateAccountCommand.class));
    }

    @Test
    @DisplayName("The account is linked to the right staffId and role")
    void accountIsLinkedToTheStaffMember() {
        String staffId = service.createStaff(request()).join();

        ArgumentCaptor<CreateAccountCommand> captor = ArgumentCaptor.forClass(CreateAccountCommand.class);
        verify(commandGateway).send(captor.capture());
        CreateAccountCommand cmd = captor.getValue();

        assertThat(cmd.getStaffId()).isEqualTo(staffId);
        assertThat(cmd.getAccountName()).isEqualTo("bsa");
        assertThat(cmd.getRole()).isEqualTo("DOCTOR");
        assertThat(cmd.getAccountId()).isNotBlank();
    }

    @Test
    @DisplayName("Duplicate email is rejected up front, no command is sent")
    void rejectsDuplicateEmail() {
        when(staffViewRepository.existsByEmail(anyString())).thenReturn(true);

        assertThat(catchThrowable(() -> service.createStaff(request()))).isNotNull();
        verify(commandGateway, never()).send(any());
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
