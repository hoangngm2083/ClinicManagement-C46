package com.clinic.c46.platform.starter;

import static org.assertj.core.api.Assertions.assertThat;

import com.clinic.c46.platform.starter.config.CommonAxonConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.util.StreamUtils;

class PlatformStarterPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withBean(ObjectMapper.class, ObjectMapper::new)
            .withUserConfiguration(CommonAxonConfig.class);

    @Test
    @DisplayName("Shared Axon, JPA and Hikari defaults are loaded from application-common.properties")
    void sharedPropertiesAreLoaded() {
        runner.run(context -> {
            var env = context.getEnvironment();
            assertThat(env.getProperty("axon.axonserver.servers")).endsWith(":8124");
            assertThat(env.getProperty("axon.axonserver.context")).isEqualTo("default");
            assertThat(env.getProperty("axon.axonserver.shortcut-queries-to-local-handlers")).isEqualTo("true");
            assertThat(env.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("update");
            assertThat(env.getProperty("spring.datasource.hikari.maximum-pool-size")).isEqualTo("20");
            assertThat(env.getProperty("axon.deadline.persistent")).isEqualTo("true");
        });
    }

    @Test
    @DisplayName("PlatformAutoConfiguration is registered for Spring Boot auto-configuration")
    void autoConfigurationIsRegistered() throws IOException {
        String imports = StreamUtils.copyToString(
                new ClassPathResource("META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports")
                        .getInputStream(),
                StandardCharsets.UTF_8);
        assertThat(imports).contains(PlatformAutoConfiguration.class.getName());
    }
}
