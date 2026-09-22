package com.clinic.c46.booking.appointment.application.scheduler;

import com.clinic.c46.booking.appointment.application.port.out.AppointmentViewRepository;
import com.clinic.c46.booking.appointment.domain.enums.AppointmentState;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.AppointmentView;
import com.clinic.c46.platform.contract.command.RemindAppointmentCommand;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.retry.annotation.EnableRetry;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Reminder sending must actually retry.
 *
 * <p>Spring Retry works through an AOP proxy, so the sender has to be its own bean: a
 * self-invocation would make {@code @Retryable} and {@code @Recover} decorative and one transient
 * network error would silently drop a patient reminder.
 */
class AppointmentReminderRetryTest {

    private AnnotationConfigApplicationContext context;
    private AppointmentReminderSender sender;
    private CommandGateway commandGateway;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext(RetryTestConfig.class);
        sender = context.getBean(AppointmentReminderSender.class);
        commandGateway = context.getBean(CommandGateway.class);
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    @Test
    @DisplayName("H2: the sender is a separate bean, so Spring proxies it and @Retryable works")
    void senderIsAProxiedBeanNotASelfInvocation() {
        assertThat(org.springframework.aop.support.AopUtils.isAopProxy(sender))
                .as("without a proxy @Retryable is purely decorative")
                .isTrue();
    }

    @Test
    @DisplayName("H2: a transient failure is retried and succeeds on the second try")
    void retriesOnTransientFailure() {
        when(commandGateway.send(any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("axon tam thoi loi")))
                .thenReturn(CompletableFuture.completedFuture(null))  // RemindAppointmentCommand lan 2
                .thenReturn(CompletableFuture.completedFuture(null)); // MarkAppointmentAsRemindedCommand

        assertThatCode(() -> sender.send("appt-1")).doesNotThrowAnyException();

        // 1st fails, 2nd resends remind + mark => 3 sends total
        verify(commandGateway, times(3)).send(any());
    }

    @Test
    @DisplayName("H2: persistent failure stops after maxAttempts and @Recover swallows it")
    void givesUpAfterMaxAttempts() {
        when(commandGateway.send(any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("axon chet")));

        assertThatCode(() -> sender.send("appt-1"))
                .as("@Recover must run so the scheduler does not break mid-list")
                .doesNotThrowAnyException();

        verify(commandGateway, times(AppointmentReminderSender.MAX_ATTEMPTS)).send(any());
    }

    @Test
    @DisplayName("On success it sends RemindAppointmentCommand then marks the appointment reminded")
    void marksAppointmentAsRemindedAfterSuccess() {
        when(commandGateway.send(any())).thenReturn(CompletableFuture.completedFuture(null));

        sender.send("appt-1");

        verify(commandGateway, times(1)).send(any(RemindAppointmentCommand.class));
        verify(commandGateway, times(1))
                .send(any(com.clinic.c46.booking.appointment.domain.command.MarkAppointmentAsRemindedCommand.class));
    }

    @Test
    @DisplayName("The scheduler delegates to the sender once per due appointment")
    void schedulerDelegatesOncePerDueAppointment() {
        AppointmentViewRepository repository = Mockito.mock(AppointmentViewRepository.class);
        AppointmentReminderSender mockSender = Mockito.mock(AppointmentReminderSender.class);
        when(repository.findByDateAndStateAndIsRemindedFalse(any(LocalDate.class), anyString()))
                .thenReturn(List.of(view("appt-1"), view("appt-2")));

        new AppointmentReminderScheduler(repository, mockSender).sendAppointmentReminders();

        verify(mockSender).send("appt-1");
        verify(mockSender).send("appt-2");
    }

    @Test
    @DisplayName("One failing appointment must not block the rest")
    void oneFailingAppointmentDoesNotStopTheRest() {
        AppointmentViewRepository repository = Mockito.mock(AppointmentViewRepository.class);
        AppointmentReminderSender mockSender = Mockito.mock(AppointmentReminderSender.class);
        when(repository.findByDateAndStateAndIsRemindedFalse(any(LocalDate.class), anyString()))
                .thenReturn(List.of(view("appt-1"), view("appt-2")));
        Mockito.doThrow(new RuntimeException("boom")).when(mockSender).send("appt-1");

        assertThatCode(() -> new AppointmentReminderScheduler(repository, mockSender).sendAppointmentReminders())
                .doesNotThrowAnyException();

        verify(mockSender).send("appt-2");
    }

    @Test
    @DisplayName("Only reminds TOMORROW appointments in state CREATED")
    void onlyRemindsTomorrowsCreatedAppointments() {
        AppointmentViewRepository repository = Mockito.mock(AppointmentViewRepository.class);
        AppointmentReminderSender mockSender = Mockito.mock(AppointmentReminderSender.class);
        when(repository.findByDateAndStateAndIsRemindedFalse(any(LocalDate.class), anyString()))
                .thenReturn(List.of());

        new AppointmentReminderScheduler(repository, mockSender).sendAppointmentReminders();

        verify(repository).findByDateAndStateAndIsRemindedFalse(
                LocalDate.now().plusDays(1), AppointmentState.CREATED.name());
    }

    private static AppointmentView view(String id) {
        AppointmentView v = new AppointmentView();
        v.setId(id);
        return v;
    }

    @EnableRetry
    @Configuration
    static class RetryTestConfig {

        @Bean
        CommandGateway commandGateway() {
            return Mockito.mock(CommandGateway.class);
        }

        @Bean
        AppointmentReminderSender appointmentReminderSender(CommandGateway gateway) {
            return new AppointmentReminderSender(gateway);
        }
    }
}
