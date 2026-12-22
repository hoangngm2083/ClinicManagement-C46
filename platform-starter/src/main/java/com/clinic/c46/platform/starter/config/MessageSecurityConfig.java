package com.clinic.c46.platform.starter.config;

import com.clinic.c46.platform.starter.security.CallerContext;
import com.clinic.c46.platform.starter.security.CallerMetadataDispatchInterceptor;
import com.clinic.c46.platform.starter.security.NoCallerContext;
import org.axonframework.commandhandling.CommandBus;
import org.axonframework.queryhandling.QueryBus;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Sends the caller's identity along with every command and query.
 *
 * <p>Registered in every service, including the ones with no Spring Security: they still dispatch messages to
 * services that authorize, and an unmarked message is refused there.
 *
 * <p>Only the command and query bus, never the event bus — see
 * {@link com.clinic.c46.platform.starter.security.MessageAuth}.
 */
@Configuration
public class MessageSecurityConfig {

    /** Fallback for a service with no Spring Security; the real one comes from PlatformSecurityAutoConfiguration. */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnMissingClass("org.springframework.security.core.context.SecurityContextHolder")
    public CallerContext noCallerContext() {
        return new NoCallerContext();
    }

    @Bean
    @ConditionalOnMissingBean
    public CallerMetadataDispatchInterceptor callerMetadataDispatchInterceptor(CallerContext callerContext) {
        return new CallerMetadataDispatchInterceptor(callerContext);
    }

    // Not an @Autowired method: building the buses needs beans of this class, which would close a cycle.
    @Bean
    public SmartInitializingSingleton stampOutgoingMessages(ObjectProvider<CommandBus> commandBus,
            ObjectProvider<QueryBus> queryBus, CallerMetadataDispatchInterceptor interceptor) {
        return () -> {
            commandBus.getObject().registerDispatchInterceptor(interceptor);
            queryBus.getObject().registerDispatchInterceptor(interceptor);
        };
    }
}
