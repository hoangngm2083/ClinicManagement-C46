package com.clinic.c46.platform.starter.security;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/**
 * Reads the caller from the Spring Security context, which {@link GatewayAuthenticationFilter} fills for HTTP
 * requests and {@link CallerAuthenticationInterceptor} fills for commands and queries off the bus.
 *
 * <p>The context is thread-bound, so a path that fills neither — a scheduler, an event processor — sees nobody.
 */
public class SecurityContextCallerContext implements CallerContext {

    @Override
    public Optional<JwtTokenVerifier.AuthenticatedUser> current() {
        return authentication()
                .map(Authentication::getPrincipal)
                .filter(JwtTokenVerifier.AuthenticatedUser.class::isInstance)
                .map(JwtTokenVerifier.AuthenticatedUser.class::cast);
    }

    @Override
    public JwtTokenVerifier.AuthenticatedUser require() {
        return current().orElseThrow(
                () -> new AuthenticationCredentialsNotFoundException("Yêu cầu không kèm danh tính người gọi"));
    }

    @Override
    public boolean isSystem() {
        return authentication().stream()
                .flatMap(authentication -> authentication.getAuthorities().stream())
                .map(GrantedAuthority::getAuthority)
                .anyMatch(MessageAuth.SYSTEM_AUTHORITY::equals);
    }

    private Optional<Authentication> authentication() {
        Authentication authentication = SecurityContextHolder.getContext()
                .getAuthentication();

        return authentication == null || !authentication.isAuthenticated()
                ? Optional.empty()
                : Optional.of(authentication);
    }
}
