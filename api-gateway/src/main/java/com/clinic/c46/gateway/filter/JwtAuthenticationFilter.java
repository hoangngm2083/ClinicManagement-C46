package com.clinic.c46.gateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.List;

/**
 * JWT authentication at the edge.
 *
 * <p>Without it the gateway is a bare reverse proxy and every downstream REST endpoint is open -
 * including {@code PATCH/DELETE /appointments/{id}} and the migration controllers that dispatch
 * bulk commands. Only AuthService has method security of its own.
 *
 * <p>Everything is blocked except the paths listed in {@code security.public-paths}. The verified
 * identity is forwarded as {@code X-Auth-*} headers, and a client-supplied copy of those is removed from every
 * request that passes through, public ones included - services downstream treat them as proof of identity.
 *
 * <p>Deploy note: a frontend call to a path not on the public list gets 401. Adjust
 * {@code security.public-paths} in properties - no code change needed.
 * {@code security.jwt.enabled=false} is an escape hatch; never leave it off in production.
 */
@Slf4j
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    /** Internal headers carrying the verified identity downstream. */
    public static final String USER_ID_HEADER = "X-Auth-User-Id";
    public static final String ACCOUNT_ID_HEADER = "X-Auth-Account-Id";
    public static final String STAFF_ID_HEADER = "X-Auth-Staff-Id";
    public static final String ROLE_HEADER = "X-Auth-Role";

    private static final String BEARER_PREFIX = "Bearer ";
    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    private final SecretKey signingKey;
    private final List<String> publicPaths;
    private final boolean enabled;

    public JwtAuthenticationFilter(
            @Value("${app.jwt.secret}") String secret,
            @Value("${security.public-paths}") List<String> publicPaths,
            @Value("${security.jwt.enabled:true}") boolean enabled) {
        this.signingKey = Keys.hmacShaKeyFor(Base64.getDecoder().decode(secret));
        this.publicPaths = publicPaths;
        this.enabled = enabled;
        if (!enabled) {
            log.warn("[JwtAuthenticationFilter] AUTHENTICATION IS OFF - every endpoint is open. "
                    + "Dev environments only.");
        }
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // Strip first and unconditionally: a service trusts these headers, so no request may carry its own copy -
        // not a public path, not a preflight, not even with authentication switched off.
        ServerHttpRequest request = withoutClientSuppliedIdentity(exchange.getRequest());
        exchange = exchange.mutate().request(request).build();

        if (!enabled) {
            return chain.filter(exchange);
        }

        // CORS preflight carries no Authorization header by definition.
        if (HttpMethod.OPTIONS.equals(request.getMethod())) {
            return chain.filter(exchange);
        }

        String path = request.getURI().getPath();
        if (isPublic(path)) {
            return chain.filter(exchange);
        }

        String authorization = request.getHeaders().getFirst("Authorization");
        Claims claims = parse(authorization);
        if (claims == null) {
            log.warn("[JwtAuthenticationFilter] Rejected {} {} - missing or invalid token",
                    request.getMethod(), path);
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        // Forward the verified identity.
        ServerHttpRequest mutated = request.mutate()
                .headers(headers -> {
                    headers.add(USER_ID_HEADER, String.valueOf(claims.getSubject()));
                    Object accountId = claims.get("accountId");
                    if (accountId != null) {
                        headers.add(ACCOUNT_ID_HEADER, String.valueOf(accountId));
                    }
                    String staffId = claims.get("staffId", String.class);
                    if (staffId != null) {
                        headers.add(STAFF_ID_HEADER, staffId);
                    }
                    String role = claims.get("role", String.class);
                    if (role != null) {
                        headers.add(ROLE_HEADER, role);
                    }
                })
                .build();

        return chain.filter(exchange.mutate().request(mutated).build());
    }

    private static ServerHttpRequest withoutClientSuppliedIdentity(ServerHttpRequest request) {
        return request.mutate()
                .headers(headers -> {
                    headers.remove(USER_ID_HEADER);
                    headers.remove(ACCOUNT_ID_HEADER);
                    headers.remove(STAFF_ID_HEADER);
                    headers.remove(ROLE_HEADER);
                })
                .build();
    }

    private boolean isPublic(String path) {
        return publicPaths.stream().anyMatch(pattern -> PATH_MATCHER.match(pattern, path));
    }

    private Claims parse(String authorization) {
        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
            return null;
        }
        try {
            return Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(authorization.substring(BEARER_PREFIX.length()).trim())
                    .getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("[JwtAuthenticationFilter] Invalid token: {}", e.getMessage());
            return null;
        }
    }

    @Override
    public int getOrder() {
        // Run early, before routing forwards the request.
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }
}
