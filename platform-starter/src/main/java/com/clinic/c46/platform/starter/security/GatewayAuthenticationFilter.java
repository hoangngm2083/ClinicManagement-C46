package com.clinic.c46.platform.starter.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Turns the gateway's {@link AuthHeaders} into an {@code Authentication} whose principal is the
 * caller, so {@code @PreAuthorize} and row-level rules have someone to ask about.
 *
 * <p>The service trusts the gateway: it verified the JWT and stripped any client-supplied copy of
 * those headers. A request without them stays anonymous, which is what makes a guarded method deny
 * it rather than serve it.
 *
 * <p>Not registered as a bean on purpose — a {@code Filter} bean would also be added to the plain
 * servlet chain. Each service puts it in its own {@code SecurityFilterChain}.
 */
public class GatewayAuthenticationFilter extends OncePerRequestFilter {

    private static final String ROLE_PREFIX = "ROLE_";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String userId = request.getHeader(AuthHeaders.USER_ID);

        if (userId != null && !userId.isBlank()
                && SecurityContextHolder.getContext().getAuthentication() == null) {

            String role = request.getHeader(AuthHeaders.ROLE);
            JwtTokenVerifier.AuthenticatedUser caller = new JwtTokenVerifier.AuthenticatedUser(
                    userId, request.getHeader(AuthHeaders.ACCOUNT_ID), request.getHeader(AuthHeaders.STAFF_ID), role);

            SecurityContextHolder.getContext()
                    .setAuthentication(new UsernamePasswordAuthenticationToken(caller, null, authorities(role)));
        }

        chain.doFilter(request, response);
    }

    /** Tokens carry a bare role name; hasRole() expects the ROLE_ prefix. */
    private List<GrantedAuthority> authorities(String role) {
        if (role == null || role.isBlank()) {
            return List.of();
        }
        String normalized = role.startsWith(ROLE_PREFIX) ? role : ROLE_PREFIX + role;
        return List.of(new SimpleGrantedAuthority(normalized));
    }
}
