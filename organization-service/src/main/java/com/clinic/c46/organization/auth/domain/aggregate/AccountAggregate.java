package com.clinic.c46.organization.auth.domain.aggregate;

import com.clinic.c46.organization.auth.domain.command.CreateAccountCommand;
import com.clinic.c46.organization.auth.domain.event.AccountCreatedEvent;
import com.clinic.c46.organization.auth.domain.service.PasswordHasher;
import lombok.NoArgsConstructor;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.modelling.command.AggregateRoot;
import org.axonframework.spring.stereotype.Aggregate;

/**
 * A login account, identified by its account name - the staff member's email.
 *
 * <p>Using the name as the identifier is what makes "no two accounts share a login" a real invariant: a second
 * creation for the same name collides on the aggregate's first event and is rejected by the event store, with no
 * window between checking and writing.
 *
 * <p>{@link PasswordHasher} is handed in by Axon's parameter resolver so hashing happens before the event exists.
 */
@Aggregate
@AggregateRoot(type = "AccountAggregate")
@NoArgsConstructor
public class AccountAggregate {

    @AggregateIdentifier
    private String accountName;

    private String staffId;

    @CommandHandler
    public AccountAggregate(CreateAccountCommand command, PasswordHasher passwordHasher) {
        if (command.accountName() == null || command.accountName().isBlank()) {
            throw new IllegalArgumentException("Tên đăng nhập không được trống");
        }
        if (command.password() == null || command.password().isBlank()) {
            throw new IllegalArgumentException("Mật khẩu không được trống");
        }

        AggregateLifecycle.apply(AccountCreatedEvent.builder()
                .accountName(command.accountName())
                .staffId(command.staffId())
                .passwordHash(passwordHasher.hash(command.password()))
                .build());
    }

    @EventSourcingHandler
    public void on(AccountCreatedEvent event) {
        this.accountName = event.accountName();
        this.staffId = event.staffId();
    }
}
