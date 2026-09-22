package com.clinic.c46.platform.starter.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.Date;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Token verification contract.
 *
 * <p>Anything that is not a correctly signed, unexpired JWT must be rejected - a raw staffId must
 * never pass, since the verified principal gates access to patient medical records.
 */
class JwtTokenVerifierTest {

    private static final String SECRET =
            "c29tZXN1cGVyc2VjcmV0a2V5Zm9yand0dG9rZW5zaWduaW5nMTIzNDU2Nzg5MA==";
    private static final String OTHER_SECRET =
            Base64.getEncoder().encodeToString("mot-secret-hoan-toan-khac-de-gia-mao-1234567890".getBytes());

    private final JwtTokenVerifier verifier = new JwtTokenVerifier(SECRET);

    private static String tokenSignedWith(String base64Secret, String accountName, String staffId,
            String role, long millisFromNow) {
        SecretKey key = Keys.hmacShaKeyFor(Base64.getDecoder().decode(base64Secret));
        Date now = new Date();
        return Jwts.builder()
                .claims(Map.of("accountId", 1, "staffId", staffId, "role", role))
                .subject(accountName)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + millisFromNow))
                .signWith(key)
                .compact();
    }

    private static String validToken() {
        return tokenSignedWith(SECRET, "bsa", "staff-1", "DOCTOR", 3_600_000L);
    }

    // --- C7: cac truong hop PHAI bi tu choi -----------------------------------

    @Test
    @DisplayName("C7: an arbitrary string (e.g. a raw staffId) is NOT accepted")
    void rejectsAnArbitraryString() {
        assertThat(verifier.verify("staff-1")).isEmpty();
        assertThat(verifier.verify("Bearer staff-1")).isEmpty();
    }

    @Test
    @DisplayName("C7: a token signed with another secret is rejected")
    void rejectsForgedSignature() {
        String forged = tokenSignedWith(OTHER_SECRET, "bsa", "staff-1", "DOCTOR", 3_600_000L);
        assertThat(verifier.verify("Bearer " + forged)).isEmpty();
    }

    @Test
    @DisplayName("C7: expired token -> rejected")
    void rejectsExpiredToken() {
        String expired = tokenSignedWith(SECRET, "bsa", "staff-1", "DOCTOR", -1_000L);
        assertThat(verifier.verify("Bearer " + expired)).isEmpty();
    }

    @Test
    @DisplayName("C7: no token -> rejected")
    void rejectsMissingToken() {
        assertThat(verifier.verify(null)).isEmpty();
        assertThat(verifier.verify("")).isEmpty();
        assertThat(verifier.verify("   ")).isEmpty();
        assertThat(verifier.verify("Bearer ")).isEmpty();
    }

    @Test
    @DisplayName("C7: a tampered token is rejected")
    void rejectsTamperedToken() {
        String token = validToken();
        String tampered = token.substring(0, token.lastIndexOf('.') + 1) + "chu-ky-gia";
        assertThat(verifier.verify("Bearer " + tampered)).isEmpty();
    }

    // --- token hop le ---------------------------------------------------------

    @Test
    @DisplayName("A valid token yields accountName, accountId, staffId and role")
    void acceptsValidToken() {
        assertThat(verifier.verify("Bearer " + validToken()))
                .hasValueSatisfying(user -> {
                    assertThat(user.accountName()).isEqualTo("bsa");
                    assertThat(user.accountId()).isEqualTo("1");
                    assertThat(user.staffId()).isEqualTo("staff-1");
                    assertThat(user.role()).isEqualTo("DOCTOR");
                });
    }

    @Test
    @DisplayName("Accepts the token with or without the Bearer prefix")
    void acceptsTokenWithOrWithoutBearerPrefix() {
        String token = validToken();
        assertThat(verifier.verify(token)).isPresent();
        assertThat(verifier.verify("Bearer " + token)).isPresent();
    }

    @Test
    @DisplayName("principalId uses the staffId, not the raw token string")
    void principalIsTheStaffId() {
        assertThat(verifier.verify("Bearer " + validToken()))
                .hasValueSatisfying(user -> assertThat(user.principalId()).isEqualTo("staff-1"));
    }

    @Test
    @DisplayName("An account with no staff member falls back to accountName as principal")
    void principalFallsBackToAccountName() {
        String token = Jwts.builder()
                .claims(Map.of("accountId", 1))
                .subject("admin")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3_600_000L))
                .signWith(Keys.hmacShaKeyFor(Base64.getDecoder().decode(SECRET)))
                .compact();

        assertThat(verifier.verify(token))
                .hasValueSatisfying(user -> assertThat(user.principalId()).isEqualTo("admin"));
    }
}
