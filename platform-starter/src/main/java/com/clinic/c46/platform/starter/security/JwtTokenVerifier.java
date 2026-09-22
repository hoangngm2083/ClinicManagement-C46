package com.clinic.c46.platform.starter.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.Optional;

/**
 * Verifies the signature and expiry of JWTs issued by AuthService.
 *
 * <p>Lives in CommonService so every service verifies the same way against the shared
 * {@code app.jwt.secret}. Verification only - AuthService alone issues tokens.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.jwt.secret")
public class JwtTokenVerifier {

    private static final String BEARER_PREFIX = "Bearer ";

    private final SecretKey signingKey;

    public JwtTokenVerifier(@Value("${app.jwt.secret}") String secret) {
        this.signingKey = Keys.hmacShaKeyFor(Base64.getDecoder().decode(secret));
    }

    /**
     * Verifies a token and returns the caller identity.
     *
     * @param rawToken the Authorization header value, with or without the "Bearer " prefix
     * @return the identity when the token is valid (correct signature, not expired), empty otherwise
     */
    public Optional<AuthenticatedUser> verify(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }

        String token = rawToken.startsWith(BEARER_PREFIX)
                ? rawToken.substring(BEARER_PREFIX.length()).trim()
                : rawToken.trim();

        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)   // throws when the signature is wrong or the token expired
                    .getPayload();

            return Optional.of(new AuthenticatedUser(
                    claims.getSubject(),
                    asString(claims.get("accountId")),
                    claims.get("staffId", String.class),
                    claims.get("role", String.class)));

        } catch (JwtException | IllegalArgumentException e) {
            log.warn("[JwtTokenVerifier] Invalid token: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private static String asString(Object claim) {
        return claim == null ? null : String.valueOf(claim);
    }

    /**
     * Identity extracted from a verified token.
     *
     * @param accountName the token subject
     * @param accountId   surrogate id of the account row; carried for downstream services, not used to authorize
     * @param staffId     staff id; null for accounts not linked to a staff member
     * @param role        role; null on legacy tokens
     */
    public record AuthenticatedUser(String accountName, String accountId, String staffId, String role) {

        /** Principal id: prefer staffId because the domain identifies people by staff member. */
        public String principalId() {
            return staffId != null ? staffId : accountName;
        }
    }
}
