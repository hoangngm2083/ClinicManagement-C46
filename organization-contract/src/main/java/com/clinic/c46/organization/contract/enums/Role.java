package com.clinic.c46.organization.contract.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Optional;

/**
 * What a staff member is allowed to be in the clinic.
 *
 * <p>Published in the contract because it is the vocabulary of the {@code role} claim every service
 * authorizes against — identity owns it, everyone else reads it. It is the only role vocabulary:
 * an account does not have a role of its own.
 *
 * <p>The numeric code is what the API and the read model store; the name is what the JWT carries.
 */
@AllArgsConstructor
@Getter
public enum Role {
    DOCTOR(0), RECEPTIONIST(1), MANAGER(2), ADMIN(3);

    private final int code;

    public static Role findByCode(int code) {
        for (Role role : Role.values()) {
            if (role.getCode() == code) {
                return role;
            }
        }
        throw new IllegalArgumentException("Invalid role code: " + code);
    }

    /** Parses a claim that arrives as a plain string, tolerating an absent or unknown value. */
    public static Optional<Role> findByName(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        for (Role role : Role.values()) {
            if (role.name().equalsIgnoreCase(name)) {
                return Optional.of(role);
            }
        }
        return Optional.empty();
    }
}
