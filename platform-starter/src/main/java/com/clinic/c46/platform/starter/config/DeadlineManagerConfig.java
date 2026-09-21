package com.clinic.c46.platform.starter.config;

import lombok.extern.slf4j.Slf4j;
import org.axonframework.common.transaction.NoTransactionManager;
import org.axonframework.common.transaction.TransactionManager;
import org.axonframework.config.ConfigurationScopeAwareProvider;
import org.axonframework.deadline.DeadlineManager;
import org.axonframework.deadline.SimpleDeadlineManager;
import org.axonframework.deadline.quartz.QuartzDeadlineManager;
import org.axonframework.messaging.ScopeAwareProvider;
import org.axonframework.serialization.Serializer;
import org.quartz.Scheduler;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.AnyNestedCondition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * Picks the {@link DeadlineManager}: Quartz (persistent) when a Scheduler exists, in-memory otherwise.
 *
 * <p>Saga deadlines MUST survive a restart, otherwise sagas hang and slots stay locked forever.
 * A service opts in by adding {@code spring-boot-starter-quartz} +
 * {@code spring.quartz.job-store-type=jdbc}.
 */
@Configuration(proxyBeanMethods = false)
@Import({DeadlineManagerConfig.QuartzDeadlineManagerConfig.class,
         DeadlineManagerConfig.InMemoryDeadlineManagerConfig.class})
public class DeadlineManagerConfig {

    /** Persistent mode toggle. On by default; turn off only in tests or a DB-less dev box. */
    public static final String PERSISTENT_PROPERTY = "axon.deadline.persistent";

    private static ScopeAwareProvider scopeAware(ObjectProvider<ScopeAwareProvider> explicit,
            ObjectProvider<org.axonframework.config.Configuration> axonConfiguration) {
        ScopeAwareProvider provided = explicit.getIfAvailable();
        if (provided != null) {
            return provided;
        }
        org.axonframework.config.Configuration cfg = axonConfiguration.getIfAvailable();
        if (cfg == null) {
            throw new IllegalStateException(
                    "No ScopeAwareProvider nor Axon Configuration available to build a DeadlineManager");
        }
        return new ConfigurationScopeAwareProvider(cfg);
    }

    private static DeadlineManager inMemory(ObjectProvider<ScopeAwareProvider> scopeAwareProvider,
            ObjectProvider<org.axonframework.config.Configuration> axonConfiguration,
            ObjectProvider<TransactionManager> transactionManager) {

        return SimpleDeadlineManager.builder()
                .scopeAwareProvider(scopeAware(scopeAwareProvider, axonConfiguration))
                .transactionManager(transactionManager.getIfAvailable(() -> NoTransactionManager.INSTANCE))
                .build();
    }

    private static void warnInMemory() {
        LOG.warn("[DeadlineManager] Using SimpleDeadlineManager (in-memory). EVERY deadline is lost on "
                + "restart, which leaves sagas hanging and slots locked forever. Dev/test only - "
                + "production needs spring-boot-starter-quartz + spring.quartz.job-store-type=jdbc.");
    }

    private static final org.slf4j.Logger LOG =
            org.slf4j.LoggerFactory.getLogger(DeadlineManagerConfig.class);

    /**
     * Production: Quartz persists deadlines to the DB so they survive a restart.
     * Only active when Quartz is on the classpath and persistence is not explicitly disabled.
     */
    @Slf4j
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(Scheduler.class)
    @ConditionalOnProperty(name = PERSISTENT_PROPERTY, havingValue = "true", matchIfMissing = true)
    static class QuartzDeadlineManagerConfig {

        @Bean
        public DeadlineManager deadlineManager(ObjectProvider<Scheduler> schedulers,
                ObjectProvider<ScopeAwareProvider> scopeAwareProvider,
                ObjectProvider<org.axonframework.config.Configuration> axonConfiguration,
                ObjectProvider<Serializer> serializer,
                ObjectProvider<TransactionManager> transactionManager) {

            Scheduler scheduler = schedulers.getIfAvailable();
            if (scheduler == null) {
                // Quartz is on the classpath but Spring Boot built no Scheduler
                // (e.g. the service has no datasource configured for Quartz).
                warnInMemory();
                return inMemory(scopeAwareProvider, axonConfiguration, transactionManager);
            }

            log.info("[DeadlineManager] Using QuartzDeadlineManager - deadlines are stored outside "
                    + "the JVM and survive a restart.");

            QuartzDeadlineManager.Builder builder = QuartzDeadlineManager.builder()
                    .scheduler(scheduler)
                    .scopeAwareProvider(scopeAware(scopeAwareProvider, axonConfiguration))
                    .transactionManager(transactionManager.getIfAvailable(() -> NoTransactionManager.INSTANCE));

            Serializer resolvedSerializer = serializer.getIfAvailable();
            if (resolvedSerializer != null) {
                builder.serializer(resolvedSerializer);
            }
            return builder.build();
        }
    }

    /**
     * Fallback: only when Quartz is absent or {@code axon.deadline.persistent=false}.
     * Deadlines are LOST when the process stops.
     */
    @Configuration(proxyBeanMethods = false)
    @Conditional(NoPersistentDeadlineManagerCondition.class)
    static class InMemoryDeadlineManagerConfig {

        @Bean
        public DeadlineManager deadlineManager(ObjectProvider<ScopeAwareProvider> scopeAwareProvider,
                ObjectProvider<org.axonframework.config.Configuration> axonConfiguration,
                ObjectProvider<TransactionManager> transactionManager) {

            warnInMemory();
            return inMemory(scopeAwareProvider, axonConfiguration, transactionManager);
        }
    }

    /**
     * Matches when Quartz is absent OR persistence is disabled - mutually exclusive with
     * {@link QuartzDeadlineManagerConfig}, so there is never a duplicate {@code deadlineManager} bean.
     */
    static class NoPersistentDeadlineManagerCondition extends AnyNestedCondition {

        NoPersistentDeadlineManagerCondition() {
            super(ConfigurationPhase.REGISTER_BEAN);
        }

        @ConditionalOnMissingClass("org.quartz.Scheduler")
        static class QuartzNotOnClasspath {
        }

        @ConditionalOnProperty(name = PERSISTENT_PROPERTY, havingValue = "false")
        static class PersistentDeadlinesDisabled {
        }
    }
}
