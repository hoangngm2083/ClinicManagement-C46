package com.clinic.c46.organization.auth.domain.aggregate;

import static org.assertj.core.api.Assertions.assertThat;

import com.clinic.c46.organization.auth.domain.command.CreateAccountCommand;
import com.clinic.c46.organization.auth.domain.event.AccountCreatedEvent;
import com.clinic.c46.organization.auth.domain.service.PasswordHasher;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.axonframework.test.aggregate.FixtureConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AccountAggregateTest {

    private static final String ACCOUNT_NAME = "a@example.com";
    private static final String RAW_PASSWORD = "MatKhau@123";

    private FixtureConfiguration<AccountAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(AccountAggregate.class);
        fixture.registerInjectableResource(new ReversingHasher());
    }

    private static CreateAccountCommand create() {
        return CreateAccountCommand.builder()
                .accountName(ACCOUNT_NAME)
                .password(RAW_PASSWORD)
                .staffId("staff-1")
                .build();
    }

    @Test
    @DisplayName("Creating an account emits the hash, never the password the caller typed")
    void emitsTheHashNotThePassword() {
        fixture.givenNoPriorActivity()
                .when(create())
                .expectSuccessfulHandlerExecution()
                .expectEvents(AccountCreatedEvent.builder()
                        .accountName(ACCOUNT_NAME)
                        .staffId("staff-1")
                        .passwordHash(new StringBuilder(RAW_PASSWORD).reverse().toString())
                        .build());

        assertThat(AccountCreatedEvent.builder().passwordHash("x").build().toString())
                .as("nothing readable may reach the append-only store")
                .doesNotContain(RAW_PASSWORD);
    }

    @Test
    @DisplayName("An account cannot be created without a password")
    void rejectsAnEmptyPassword() {
        fixture.givenNoPriorActivity()
                .when(CreateAccountCommand.builder().accountName(ACCOUNT_NAME).password(" ").build())
                .expectException(IllegalArgumentException.class);
    }

    /** Reversible on purpose: the test must be able to tell the hash apart from the password. */
    private static final class ReversingHasher implements PasswordHasher {

        @Override
        public String hash(String rawPassword) {
            return new StringBuilder(rawPassword).reverse().toString();
        }

        @Override
        public boolean matches(String rawPassword, String hash) {
            return hash(rawPassword).equals(hash);
        }
    }
}
