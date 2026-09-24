package com.clinic.c46.organization.auth.infrastructure.security;

import com.clinic.c46.organization.auth.application.port.out.TokenIssuer;
import com.clinic.c46.organization.auth.infrastructure.config.JwtProperties;
import com.clinic.c46.organization.contract.enums.Role;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

@Component
@RequiredArgsConstructor
@Slf4j
public class JwtService implements TokenIssuer {

    private final JwtProperties jwtProperties;

    @Override
    public String accessTokenFor(String accountName, Integer accountId, String staffId, Role role) {
        return generateAccessToken(accountName, accountId, staffId, role);
    }

    @Override
    public String refreshTokenFor(String accountName) {
        return generateRefreshToken(accountName);
    }

    @Override
    public Optional<String> accountNameOfValidRefreshToken(String refreshToken) {
        try {
            String accountName = extractUsername(refreshToken);
            return isTokenExpired(refreshToken) ? Optional.empty() : Optional.ofNullable(accountName);
        } catch (JwtException | IllegalArgumentException e) {
            // A token we cannot read is simply not a valid one; the caller gets no detail.
            log.warn("[JwtService] Rejected a refresh token: {}", e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * @param role the role of the staff member behind this account, or null when the account is not
     *             linked to one — a token without the claim grants no authority anywhere
     */
    public String generateAccessToken(String accountName, Integer accountId, String staffId, Role role) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("accountId", accountId);
        if (staffId != null) {
            claims.put("staffId", staffId);
        }
        if (role != null) {
            claims.put("role", role.name());
        }
        return createToken(claims, accountName, jwtProperties.getAccessTokenExpiration());
    }

    public String generateRefreshToken(String accountName) {
        return createToken(new HashMap<>(), accountName, jwtProperties.getRefreshTokenExpiration());
    }

    private String createToken(Map<String, Object> claims, String subject, Long expiration) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expiration);

        return Jwts.builder()
                .claims(claims)
                .subject(subject)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(getSigningKey())
                .compact();
    }

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public Integer extractAccountId(String token) {
        return extractClaim(token, claims -> claims.get("accountId", Integer.class));
    }

    public String extractStaffId(String token) {
        return extractClaim(token, claims -> claims.get("staffId", String.class));
    }

    public String extractRole(String token) {
        return extractClaim(token, claims -> claims.get("role", String.class));
    }

    public Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private Boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    public Boolean validateToken(String token, String username) {
        final String extractedUsername = extractUsername(token);
        return (extractedUsername.equals(username) && !isTokenExpired(token));
    }

    private SecretKey getSigningKey() {
        byte[] keyBytes = Base64.getDecoder().decode(jwtProperties.getSecret());
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
