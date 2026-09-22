package com.clinic.c46.booking.appointment.application.scheduler;

import com.clinic.c46.booking.appointment.application.port.out.MedicalPackageRepViewRepository;
import com.clinic.c46.booking.appointment.application.port.out.SlotViewRepository;
import com.clinic.c46.booking.appointment.domain.command.CreateSlotCommand;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.MedicalPackageRepView;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.retry.annotation.EnableRetry;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Slot creation must actually retry.
 *
 * <p>Same proxy rule as the reminder: nesting this inside the scheduler bypassed the AOP proxy and
 * disabled both {@code @Transactional} and {@code @Retryable}.
 */
class CreateSlotRetryTest {

    private static final LocalDate DATE = LocalDate.of(2026, 5, 20);

    private AnnotationConfigApplicationContext context;
    private SlotCreator slotCreator;
    private CommandGateway commandGateway;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext();
        Map<String, Object> props = new HashMap<>();
        props.put("slot.creation.default-max-quantity", 50);
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", props));
        context.register(RetryTestConfig.class);
        context.refresh();

        slotCreator = context.getBean(SlotCreator.class);
        commandGateway = context.getBean(CommandGateway.class);
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    @Test
    @DisplayName("H2: SlotCreator is a separate proxied bean, so @Retryable takes effect")
    void slotCreatorIsAProxiedBean() {
        assertThat(org.springframework.aop.support.AopUtils.isAopProxy(slotCreator)).isTrue();
    }

    @Test
    @DisplayName("H2: a transient slot-creation failure is retried and succeeds")
    void retriesOnTransientFailure() {
        when(commandGateway.send(any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("axon tam thoi loi")))
                .thenReturn(CompletableFuture.completedFuture(null));

        assertThatCode(() -> slotCreator.createSlot(DATE, 0, "pkg-1")).doesNotThrowAnyException();

        verify(commandGateway, times(2)).send(any());
    }

    @Test
    @DisplayName("H2: loi keo dai -> dung sau maxAttempts, @Recover nuot loi")
    void givesUpAfterMaxAttempts() {
        when(commandGateway.send(any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("axon chet")));

        assertThatCode(() -> slotCreator.createSlot(DATE, 0, "pkg-1")).doesNotThrowAnyException();

        verify(commandGateway, times(SlotCreator.MAX_ATTEMPTS)).send(any());
    }

    @Test
    @DisplayName("CreateSlotCommand carries the right date/shift/package/maxQuantity")
    void sendsAWellFormedCommand() {
        when(commandGateway.send(any())).thenReturn(CompletableFuture.completedFuture(null));

        slotCreator.createSlot(DATE, 1, "pkg-7");

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(commandGateway).send(captor.capture());
        assertThat(captor.getValue()).isInstanceOfSatisfying(CreateSlotCommand.class, cmd -> {
            assertThat(cmd.date()).isEqualTo(DATE);
            assertThat(cmd.shift()).isEqualTo(1);
            assertThat(cmd.medicalPackageId()).isEqualTo("pkg-7");
            assertThat(cmd.maxQuantity()).isEqualTo(50);
            assertThat(cmd.slotId()).isNotBlank();
        });
    }

    // --- scheduler uy quyen -------------------------------------------------

    @Test
    @DisplayName("The scheduler creates both shifts for every package without a slot")
    void createsBothShiftsForEveryPackage() {
        SlotViewRepository slotRepo = Mockito.mock(SlotViewRepository.class);
        MedicalPackageRepViewRepository packageRepo = Mockito.mock(MedicalPackageRepViewRepository.class);
        SlotCreator creator = Mockito.mock(SlotCreator.class);
        when(packageRepo.findAll()).thenReturn(List.of(pkg("pkg-1"), pkg("pkg-2")));
        when(slotRepo.existsByDateAndShiftAndMedicalPackageId(any(), anyInt(), anyString())).thenReturn(false);

        int created = scheduler(slotRepo, packageRepo, creator).createSlotsForDate(DATE);

        assertThat(created).isEqualTo(4);
        verify(creator).createSlot(DATE, 0, "pkg-1");
        verify(creator).createSlot(DATE, 1, "pkg-1");
        verify(creator).createSlot(DATE, 0, "pkg-2");
        verify(creator).createSlot(DATE, 1, "pkg-2");
    }

    @Test
    @DisplayName("An existing slot is not created twice")
    void skipsExistingSlots() {
        SlotViewRepository slotRepo = Mockito.mock(SlotViewRepository.class);
        MedicalPackageRepViewRepository packageRepo = Mockito.mock(MedicalPackageRepViewRepository.class);
        SlotCreator creator = Mockito.mock(SlotCreator.class);
        when(packageRepo.findAll()).thenReturn(List.of(pkg("pkg-1")));
        when(slotRepo.existsByDateAndShiftAndMedicalPackageId(any(), anyInt(), anyString())).thenReturn(true);

        int created = scheduler(slotRepo, packageRepo, creator).createSlotsForDate(DATE);

        assertThat(created).isZero();
        verify(creator, never()).createSlot(any(), anyInt(), anyString());
    }

    @Test
    @DisplayName("No packages yet -> no slots created, no error")
    void doesNothingWithoutPackages() {
        SlotViewRepository slotRepo = Mockito.mock(SlotViewRepository.class);
        MedicalPackageRepViewRepository packageRepo = Mockito.mock(MedicalPackageRepViewRepository.class);
        SlotCreator creator = Mockito.mock(SlotCreator.class);
        when(packageRepo.findAll()).thenReturn(List.of());

        assertThat(scheduler(slotRepo, packageRepo, creator).createSlotsForDate(DATE)).isZero();
        verify(creator, never()).createSlot(any(), anyInt(), anyString());
    }

    private static CreateSlotScheduler scheduler(SlotViewRepository slotRepo,
            MedicalPackageRepViewRepository packageRepo, SlotCreator creator) {
        CreateSlotScheduler s = new CreateSlotScheduler(slotRepo, packageRepo, creator);
        ReflectionTestUtils.setField(s, "weeksAhead", 4);
        return s;
    }

    private static MedicalPackageRepView pkg(String id) {
        MedicalPackageRepView v = new MedicalPackageRepView();
        v.setMedicalPackageId(id);
        v.setMedicalPackageName("Goi " + id);
        return v;
    }

    @EnableRetry
    @Configuration
    static class RetryTestConfig {

        @Bean
        static org.springframework.context.support.PropertySourcesPlaceholderConfigurer placeholders() {
            return new org.springframework.context.support.PropertySourcesPlaceholderConfigurer();
        }

        @Bean
        CommandGateway commandGateway() {
            return Mockito.mock(CommandGateway.class);
        }

        @Bean
        SlotCreator slotCreator(CommandGateway gateway) {
            return new SlotCreator(gateway);
        }
    }
}
