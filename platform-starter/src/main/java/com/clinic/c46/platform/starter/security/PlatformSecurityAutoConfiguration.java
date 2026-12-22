package com.clinic.c46.platform.starter.security;

import org.axonframework.commandhandling.CommandBus;
import org.axonframework.queryhandling.QueryBus;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Security beans for the services that authenticate callers. Spring Security is optional in this
 * starter, so services without it (booking, platform today) skip this whole class.
 */
@AutoConfiguration
@ConditionalOnClass(SecurityContextHolder.class)
public class PlatformSecurityAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public CallerContext callerContext() {
        return new SecurityContextCallerContext();
    }

    @Bean
    @ConditionalOnMissingBean
    public SecurityExceptionHandler securityExceptionHandler() {
        return new SecurityExceptionHandler();
    }

    @Bean
    @ConditionalOnMissingBean
    public CallerAuthenticationInterceptor callerAuthenticationInterceptor() {
        return new CallerAuthenticationInterceptor();
    }

    /**
     * Handlers of commands and queries run with the caller's identity in the {@code SecurityContext}. Event
     * processors deliberately get nothing: see {@link MessageAuth}.
     */
    // Not an @Autowired method: building the buses needs beans of this class, which would close a cycle.
    @Bean
    public SmartInitializingSingleton authenticateIncomingMessages(ObjectProvider<CommandBus> commandBus,
            ObjectProvider<QueryBus> queryBus, CallerAuthenticationInterceptor interceptor) {
        return () -> {
            commandBus.getObject().registerHandlerInterceptor(interceptor);
            queryBus.getObject().registerHandlerInterceptor(interceptor);
        };
    }
}
