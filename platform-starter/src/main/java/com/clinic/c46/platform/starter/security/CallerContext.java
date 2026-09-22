package com.clinic.c46.platform.starter.security;

import java.util.Optional;

/**
 * Who is asking.
 *
 * <p>Application code depends on this rather than on {@code SecurityContextHolder} so an
 * authorization rule stays unit-testable, and so the identity can come from somewhere else when a
 * call does not arrive over HTTP — a command or query carries it as metadata, see {@link MessageAuth}.
 */
public interface CallerContext {

    Optional<JwtTokenVerifier.AuthenticatedUser> current();

    /**
     * The caller, or a failure when the request carried no identity.
     *
     * @throws org.springframework.security.authentication.AuthenticationCredentialsNotFoundException
     *         when nobody is authenticated
     */
    JwtTokenVerifier.AuthenticatedUser require();

    /**
     * Whether this is the system acting on its own behalf — a scheduler, a saga, another service's event handler.
     *
     * <p>A rule that narrows what a person may see has nobody to narrow by in that case and must say so
     * explicitly, not fall through to "no identity, therefore nothing".
     */
    boolean isSystem();
}
