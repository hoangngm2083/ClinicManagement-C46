package com.clinic.c46.platform.starter.config;

import org.axonframework.common.transaction.NoTransactionManager;
import org.axonframework.common.transaction.TransactionManager;
import org.axonframework.deadline.DeadlineManager;
import org.axonframework.deadline.SimpleDeadlineManager;
import org.axonframework.deadline.quartz.QuartzDeadlineManager;
import org.axonframework.messaging.ScopeAwareProvider;
import org.axonframework.serialization.Serializer;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.quartz.Scheduler;
import org.quartz.SchedulerContext;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Which {@link DeadlineManager} gets wired.
 *
 * <p>{@link SimpleDeadlineManager} keeps deadlines in a JVM executor, so a restart silently drops
 * every saga timeout - hanging sagas, slots locked forever. With Quartz on the classpath the
 * persistent manager must win.
 */
class DeadlineManagerConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of())
            .withUserConfiguration(DeadlineManagerConfig.class);

    @Test
    @DisplayName("C5: with Quartz the DeadlineManager is QuartzDeadlineManager (survives restart)")
    void usesPersistentQuartzDeadlineManagerWhenSchedulerIsAvailable() {
        runner.withUserConfiguration(QuartzPresent.class)
                .run(ctx -> {
                    assertThat(ctx).hasSingleBean(DeadlineManager.class);
                    assertThat(ctx.getBean(DeadlineManager.class))
                            .as("deadlines must be stored outside the JVM")
                            .isInstanceOf(QuartzDeadlineManager.class)
                            .isNotInstanceOf(SimpleDeadlineManager.class);
                });
    }

    @Test
    @DisplayName("C5: explicitly disabled -> falls back to SimpleDeadlineManager (dev/test only)")
    void fallsBackToInMemoryOnlyWhenExplicitlyDisabled() {
        runner.withUserConfiguration(QuartzPresent.class)
                .withPropertyValues("axon.deadline.persistent=false")
                .run(ctx -> assertThat(ctx.getBean(DeadlineManager.class))
                        .isInstanceOf(SimpleDeadlineManager.class));
    }

    @Test
    @DisplayName("C5: no Scheduler bean still yields a DeadlineManager so startup does not fail")
    void stillProvidesADeadlineManagerWithoutAScheduler() {
        runner.withUserConfiguration(QuartzAbsent.class)
                .run(ctx -> {
                    assertThat(ctx).hasSingleBean(DeadlineManager.class);
                    assertThat(ctx.getBean(DeadlineManager.class)).isInstanceOf(SimpleDeadlineManager.class);
                });
    }

    @Test
    @DisplayName("C5: exactly ONE DeadlineManager bean, never two competing")
    void exposesExactlyOneDeadlineManager() {
        runner.withUserConfiguration(QuartzPresent.class)
                .run(ctx -> assertThat(ctx.getBeanNamesForType(DeadlineManager.class)).hasSize(1));
    }

    // --- test doubles -------------------------------------------------------

    @Configuration(proxyBeanMethods = false)
    static class QuartzAbsent {
        @Bean
        ScopeAwareProvider scopeAwareProvider() {
            return Mockito.mock(ScopeAwareProvider.class);
        }

        @Bean
        Serializer serializer() {
            return Mockito.mock(Serializer.class);
        }

        @Bean
        TransactionManager transactionManager() {
            return NoTransactionManager.INSTANCE;
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class QuartzPresent extends QuartzAbsent {
        @Bean
        Scheduler scheduler() throws Exception {
            Scheduler scheduler = Mockito.mock(Scheduler.class);
            Mockito.when(scheduler.getContext()).thenReturn(new SchedulerContext());
            return scheduler;
        }
    }
}
