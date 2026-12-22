package com.clinic.c46.platform.starter.security;

import com.clinic.c46.platform.starter.config.MessageSecurityConfig;
import org.axonframework.commandhandling.CommandBus;
import org.axonframework.queryhandling.QueryBus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class MessageSecurityWiringTest {

    /** Like Axon's configurer, these buses need the interceptors to be built. */
    @Configuration(proxyBeanMethods = false)
    static class BusesNeedingInterceptors {

        @Bean
        CommandBus commandBus(CallerMetadataDispatchInterceptor dispatch, CallerAuthenticationInterceptor handle) {
            return mock(CommandBus.class);
        }

        @Bean
        QueryBus queryBus(CallerMetadataDispatchInterceptor dispatch, CallerAuthenticationInterceptor handle) {
            return mock(QueryBus.class);
        }
    }

    @Test
    @DisplayName("The context starts and both buses get both interceptors")
    void registersInterceptorsWithoutABeanCycle() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(PlatformSecurityAutoConfiguration.class))
                .withUserConfiguration(MessageSecurityConfig.class, BusesNeedingInterceptors.class)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    CommandBus commandBus = context.getBean(CommandBus.class);
                    QueryBus queryBus = context.getBean(QueryBus.class);
                    CallerMetadataDispatchInterceptor dispatch =
                            context.getBean(CallerMetadataDispatchInterceptor.class);
                    CallerAuthenticationInterceptor handle = context.getBean(CallerAuthenticationInterceptor.class);

                    verify(commandBus).registerDispatchInterceptor(dispatch);
                    verify(queryBus).registerDispatchInterceptor(dispatch);
                    verify(commandBus).registerHandlerInterceptor(handle);
                    verify(queryBus).registerHandlerInterceptor(handle);
                });
    }
}
