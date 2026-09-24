package com.clinic.c46.organization.auth.application.port.out;

import com.clinic.c46.organization.contract.enums.Role;

import java.util.Optional;

/**
 * Mints and checks the tokens this service hands out. Named for what it does, not for JWT: the
 * application should not have to change when the token format does.
 */
public interface TokenIssuer {

    String accessTokenFor(String accountName, Integer accountId, String staffId, Role role);

    String refreshTokenFor(String accountName);

    /** Empty when the token is unreadable, tampered with or expired — one question, one answer. */
    Optional<String> accountNameOfValidRefreshToken(String refreshToken);
}
