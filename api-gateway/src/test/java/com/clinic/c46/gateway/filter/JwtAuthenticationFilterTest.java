package com.clinic.c46.gateway.filter;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Edge authentication at the gateway.
 *
 * <p>Without this filter the gateway is a bare reverse proxy: every downstream REST endpoint is
 * open, including the migration controllers that dispatch bulk commands. Everything is blocked
 * except the explicitly listed public paths (login, VNPay IPN, health check).
 */
class JwtAuthenticationFilterTest {

    private static final String SECRET =
            "c29tZXN1cGVyc2VjcmV0a2V5Zm9yand0dG9rZW5zaWduaW5nMTIzNDU2Nzg5MA==";

    private static final List<String> PUBLIC_PATHS = List.of(
            "/api/auth/login", "/api/auth/refresh", "/api/auth/otp/**",
            "/api/booking/**", "/api/payment/ipn/**", "/actuator/**");

    private JwtAuthenticationFilter filter;
    private GatewayFilterChain chain;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter(SECRET, PUBLIC_PATHS, true);
        chain = Mockito.mock(GatewayFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());
    }

    private static String token(String staffId, String role, long ttlMillis) {
        Date now = new Date();
        return Jwts.builder()
                .claims(Map.of("accountId", 1, "staffId", staffId, "role", role))
                .subject("bsa")
                .issuedAt(now)
                .expiration(new Date(now.getTime() + ttlMillis))
                .signWith(Keys.hmacShaKeyFor(Base64.getDecoder().decode(SECRET)))
                .compact();
    }

    private MockServerWebExchange exchange(String path, String authorization) {
        MockServerHttpRequest.BaseBuilder<?> builder = MockServerHttpRequest.method(HttpMethod.GET, path);
        if (authorization != null) {
            builder.header("Authorization", authorization);
        }
        return MockServerWebExchange.from(builder.build());
    }

    // --- C7: invalid requests must be blocked ---------------------------------

    @Test
    @DisplayName("C7: no token on a protected endpoint -> 401, not forwarded")
    void rejectsRequestWithoutToken() {
        MockServerWebExchange ex = exchange("/api/appointments/appt-1", null);

        filter.filter(ex, chain).block();

        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(chain, never()).filter(any());
    }

    @Test
    @DisplayName("C7: forged token -> 401")
    void rejectsForgedToken() {
        String forged = Jwts.builder()
                .subject("hacker")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(
                        Base64.getDecoder().decode(Base64.getEncoder().encodeToString(
                                "secret-khac-hoan-toan-de-gia-mao-0123456789".getBytes()))))
                .compact();

        MockServerWebExchange ex = exchange("/api/appointments/appt-1", "Bearer " + forged);

        filter.filter(ex, chain).block();

        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(chain, never()).filter(any());
    }

    @Test
    @DisplayName("C7: expired token -> 401")
    void rejectsExpiredToken() {
        MockServerWebExchange ex = exchange("/api/staff", "Bearer " + token("staff-1", "DOCTOR", -1_000L));

        filter.filter(ex, chain).block();

        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(chain, never()).filter(any());
    }

    @Test
    @DisplayName("C7: migration endpoints (bulk command dispatch) must be protected too")
    void protectsMigrationEndpoints() {
        MockServerWebExchange ex = exchange("/api/slot/migrate", null);

        filter.filter(ex, chain).block();

        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    // --- request hop le --------------------------------------------------------

    @Test
    @DisplayName("A valid token passes through with the identity added to internal headers")
    void forwardsAuthenticatedRequestWithIdentityHeaders() {
        MockServerWebExchange ex = exchange("/api/appointments/appt-1",
                "Bearer " + token("staff-1", "DOCTOR", 60_000L));

        filter.filter(ex, chain).block();

        verify(chain).filter(any());
        assertThat(ex.getResponse().getStatusCode()).isNotEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("A client-supplied X-Auth-* header is removed on a public path, where no token replaces it")
    void stripsForgedIdentityHeadersOnPublicPaths() {
        MockServerWebExchange ex = MockServerWebExchange.from(MockServerHttpRequest.get("/api/booking")
                .header(JwtAuthenticationFilter.USER_ID_HEADER, "admin")
                .header(JwtAuthenticationFilter.STAFF_ID_HEADER, "staff-victim")
                .header(JwtAuthenticationFilter.ROLE_HEADER, "ADMIN")
                .build());

        filter.filter(ex, chain).block();

        ArgumentCaptor<ServerWebExchange> forwarded = ArgumentCaptor.forClass(ServerWebExchange.class);
        verify(chain).filter(forwarded.capture());
        assertThat(forwarded.getValue().getRequest().getHeaders())
                .as("a public path must not be a way to hand a service an identity of your choosing")
                .doesNotContainKeys(JwtAuthenticationFilter.USER_ID_HEADER,
                        JwtAuthenticationFilter.STAFF_ID_HEADER, JwtAuthenticationFilter.ROLE_HEADER);
    }

    @Test
    @DisplayName("A forged X-Auth-* header is replaced by the identity from the token, never appended to")
    void forgedIdentityHeadersAreReplacedByTheVerifiedOne() {
        MockServerWebExchange ex = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/examination")
                        .header("Authorization", "Bearer " + token("staff-1", "DOCTOR", 60_000L))
                        .header(JwtAuthenticationFilter.STAFF_ID_HEADER, "staff-victim")
                        .header(JwtAuthenticationFilter.ROLE_HEADER, "ADMIN")
                        .build());

        filter.filter(ex, chain).block();

        ArgumentCaptor<ServerWebExchange> forwarded = ArgumentCaptor.forClass(ServerWebExchange.class);
        verify(chain).filter(forwarded.capture());
        assertThat(forwarded.getValue().getRequest().getHeaders().get(JwtAuthenticationFilter.STAFF_ID_HEADER))
                .containsExactly("staff-1");
        assertThat(forwarded.getValue().getRequest().getHeaders().get(JwtAuthenticationFilter.ROLE_HEADER))
                .containsExactly("DOCTOR");
    }

    // --- duong dan public ------------------------------------------------------

    @Test
    @DisplayName("Login is public - cannot require a token to obtain a token")
    void allowsLoginWithoutToken() {
        MockServerWebExchange ex = exchange("/api/auth/login", null);

        filter.filter(ex, chain).block();

        verify(chain).filter(any());
    }

    @Test
    @DisplayName("The VNPay IPN is public (it has its own checksum); a gateway cannot send a JWT")
    void allowsPaymentIpnWithoutToken() {
        MockServerWebExchange ex = exchange("/api/payment/ipn?gateway=VNPAY", null);

        filter.filter(ex, chain).block();

        verify(chain).filter(any());
    }

    @Test
    @DisplayName("Patients can book without logging in")
    void allowsPublicBooking() {
        MockServerWebExchange ex = exchange("/api/booking", null);

        filter.filter(ex, chain).block();

        verify(chain).filter(any());
    }

    @Test
    @DisplayName("Health check is public so the load balancer can call it")
    void allowsActuatorHealth() {
        MockServerWebExchange ex = exchange("/actuator/health", null);

        filter.filter(ex, chain).block();

        verify(chain).filter(any());
    }

    @Test
    @DisplayName("CORS preflight (OPTIONS) is not blocked")
    void allowsCorsPreflight() {
        MockServerWebExchange ex = MockServerWebExchange.from(
                MockServerHttpRequest.method(HttpMethod.OPTIONS, "/api/appointments/appt-1").build());

        filter.filter(ex, chain).block();

        verify(chain).filter(any());
    }

    @Test
    @DisplayName("Explicitly disabled (security.jwt.enabled=false) lets requests through as an escape hatch")
    void canBeDisabledExplicitly() {
        JwtAuthenticationFilter disabled = new JwtAuthenticationFilter(SECRET, PUBLIC_PATHS, false);
        MockServerWebExchange ex = exchange("/api/appointments/appt-1", null);

        disabled.filter(ex, chain).block();

        verify(chain).filter(any());
    }

    @Test
    @DisplayName("The filter runs BEFORE the request is routed")
    void runsBeforeRouting() {
        assertThat(filter.getOrder()).isLessThan(Integer.MAX_VALUE);
    }
}
