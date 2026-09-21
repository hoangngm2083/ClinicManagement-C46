package com.clinic.c46.booking.appointment.application.scheduler;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Config-level guard for persistent deadlines.
 *
 * <p>Persistence only works if the Quartz tables survive a restart. The stock Quartz DDL starts
 * with {@code DROP TABLE}, so {@code initialize-schema=always} would wipe every pending deadline on
 * each boot - silently, because the app still starts fine.
 */
class QuartzDeadlineConfigurationTest {

    private static Properties applicationProperties() throws IOException {
        Properties props = new Properties();
        try (InputStream in = QuartzDeadlineConfigurationTest.class
                .getResourceAsStream("/application.properties")) {
            assertThat(in).as("could not read application.properties").isNotNull();
            props.load(in);
        }
        return props;
    }

    @Test
    @DisplayName("C5: Quartz uses the JDBC JobStore, not memory")
    void usesJdbcJobStore() throws IOException {
        assertThat(applicationProperties().getProperty("spring.quartz.job-store-type"))
                .as("job-store-type=memory dong nghia deadline mat khi restart")
                .isEqualTo("jdbc");
    }

    @Test
    @DisplayName("C5: initialize-schema must NOT be always (the Quartz script starts with DROP TABLE)")
    void doesNotRecreateTheSchemaOnEveryStartup() throws IOException {
        assertThat(applicationProperties().getProperty("spring.quartz.jdbc.initialize-schema"))
                .as("always => DROP TABLE moi lan boot => mat sach deadline => bug C5 quay lai")
                .isEqualTo("never");
    }

    @Test
    @DisplayName("C5: clustering on, so each deadline fires ONCE across instances")
    void enablesClustering() throws IOException {
        assertThat(applicationProperties()
                .getProperty("spring.quartz.properties.org.quartz.jobStore.isClustered"))
                .isEqualTo("true");
    }

    @Test
    @DisplayName("C5: uses PostgreSQLDelegate for the JobStore")
    void usesThePostgresDelegate() throws IOException {
        assertThat(applicationProperties()
                .getProperty("spring.quartz.properties.org.quartz.jobStore.driverDelegateClass"))
                .isEqualTo("org.quartz.impl.jdbcjobstore.PostgreSQLDelegate");
    }
}
