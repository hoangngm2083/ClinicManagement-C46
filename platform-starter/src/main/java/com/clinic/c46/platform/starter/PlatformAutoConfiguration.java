package com.clinic.c46.platform.starter;

import com.clinic.c46.platform.starter.config.AxonValidationConfig;
import com.clinic.c46.platform.starter.config.CommonAxonConfig;
import com.clinic.c46.platform.starter.config.CommonRetryConfig;
import com.clinic.c46.platform.starter.config.CommonSpringCacheConfig;
import com.clinic.c46.platform.starter.config.DeadlineManagerConfig;
import com.clinic.c46.platform.starter.config.EventProcessorErrorHandlingConfig;
import com.clinic.c46.platform.starter.config.MessageSecurityConfig;
import com.clinic.c46.platform.starter.exception.BaseGlobalExceptionHandler;
import com.clinic.c46.platform.starter.helper.PageAndSortHelperImpl;
import com.clinic.c46.platform.starter.helper.SpecificationBuilderImpl;
import com.clinic.c46.platform.starter.security.JwtTokenVerifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Import;

/**
 * Registers the shared technical beans in every service that has this starter on its classpath.
 *
 * <p>Classes are listed explicitly instead of component-scanned so a service never picks up a bean
 * just because it happens to live in the same package tree.
 */
@AutoConfiguration
@Import({
        CommonAxonConfig.class,
        AxonValidationConfig.class,
        CommonRetryConfig.class,
        CommonSpringCacheConfig.class,
        DeadlineManagerConfig.class,
        EventProcessorErrorHandlingConfig.class,
        BaseGlobalExceptionHandler.class,
        PageAndSortHelperImpl.class,
        SpecificationBuilderImpl.class,
        JwtTokenVerifier.class,
        MessageSecurityConfig.class
})
public class PlatformAutoConfiguration {
}
