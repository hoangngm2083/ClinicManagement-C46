package com.clinic.c46.organization.auth.domain.service;

/**
 * Turns a password into something storable, and checks one against it.
 *
 * <p>Declared here because {@code AccountAggregate} hashes before it emits: the event store is append-only, so what
 * leaves the aggregate must already be unreadable. The algorithm is an infrastructure choice and stays there.
 */
public interface PasswordHasher {

    String hash(String rawPassword);

    boolean matches(String rawPassword, String hash);
}
