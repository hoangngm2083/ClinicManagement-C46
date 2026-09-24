package com.clinic.c46.organization.auth.domain.event;

import lombok.Builder;

/**
 * A login account was created.
 *
 * @param passwordHash already hashed by the aggregate; the event store is append-only and replayed, so nothing
 *                     readable may be put here
 */
@Builder
public record AccountCreatedEvent(String accountName, String staffId, String passwordHash) {
}
