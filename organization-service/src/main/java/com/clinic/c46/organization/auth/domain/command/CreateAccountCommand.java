package com.clinic.c46.organization.auth.domain.command;

import lombok.Builder;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

/**
 * Creates the login account of a staff member.
 *
 * <p>The account name is the aggregate identifier, so "one account per login name" is enforced by the event store
 * itself rather than by a read-then-write that another request can slip between.
 *
 * <p>This is the one message that carries a raw password. It never reaches an event: the aggregate hashes it first.
 */
@Builder
public record CreateAccountCommand(@TargetAggregateIdentifier String accountName, String password, String staffId) {
}
