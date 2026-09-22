package com.clinic.c46.platform.starter.security;

import java.util.Optional;

/**
 * The caller context of a service that authenticates nobody: everything it does, it does on its own behalf.
 *
 * <p>Booking and platform have no Spring Security on the classpath, but they still dispatch commands and queries
 * to services that do. This gives {@link CallerMetadataDispatchInterceptor} something to ask, so those messages
 * go out marked as system instead of unmarked — which the receiving side would refuse.
 */
public class NoCallerContext implements CallerContext {

    @Override
    public Optional<JwtTokenVerifier.AuthenticatedUser> current() {
        return Optional.empty();
    }

    @Override
    public JwtTokenVerifier.AuthenticatedUser require() {
        throw new IllegalStateException("Service này không xác thực người gọi");
    }

    @Override
    public boolean isSystem() {
        return true;
    }
}
