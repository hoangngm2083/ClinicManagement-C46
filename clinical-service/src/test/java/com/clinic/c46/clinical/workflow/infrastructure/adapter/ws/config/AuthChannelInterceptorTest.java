package com.clinic.c46.clinical.workflow.infrastructure.adapter.ws.config;

import com.clinic.c46.platform.starter.security.JwtTokenVerifier;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.mockito.Mockito;

import java.util.Base64;
import java.util.Date;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * WebSocket authentication contract.
 *
 * <p>The principal must come from a verified claim. Accepting the raw header would let anyone
 * connect as a given doctor and receive {@code QueueItemResponse} - patient medical records.
 */
class AuthChannelInterceptorTest {

    private static final String SECRET =
            "c29tZXN1cGVyc2VjcmV0a2V5Zm9yand0dG9rZW5zaWduaW5nMTIzNDU2Nzg5MA==";

    private final JwtTokenVerifier verifier = new JwtTokenVerifier(SECRET);
    private final AuthChannelInterceptor interceptor = new AuthChannelInterceptor(verifier);
    private final MessageChannel channel = Mockito.mock(MessageChannel.class);

    private static String validTokenFor(String staffId) {
        Date now = new Date();
        return Jwts.builder()
                .claims(Map.of("accountId", 1, "staffId", staffId, "role", "DOCTOR"))
                .subject("bsa")
                .issuedAt(now)
                .expiration(new Date(now.getTime() + 3_600_000L))
                .signWith(Keys.hmacShaKeyFor(Base64.getDecoder().decode(SECRET)))
                .compact();
    }

    private Message<?> connectWith(String authorizationHeader) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        if (authorizationHeader != null) {
            accessor.setNativeHeader("Authorization", authorizationHeader);
        }
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private static StompHeaderAccessor accessorOf(Message<?> message) {
        return StompHeaderAccessor.wrap(message);
    }

    // --- C7: cac ket noi PHAI bi tu choi ---------------------------------------

    @Test
    @DisplayName("C7: connecting with a raw staffId instead of a JWT is REJECTED")
    void rejectsRawStaffIdAsCredential() {
        assertThatThrownBy(() -> interceptor.preSend(connectWith("Bearer staff-1"), channel))
                .as("this is the attack: guess a staffId and read patient records")
                .isInstanceOf(org.springframework.messaging.MessagingException.class);
    }

    @Test
    @DisplayName("C7: connecting without an Authorization header is REJECTED")
    void rejectsMissingCredentials() {
        assertThatThrownBy(() -> interceptor.preSend(connectWith(null), channel))
                .isInstanceOf(org.springframework.messaging.MessagingException.class);
    }

    @Test
    @DisplayName("C7: a tampered signature is REJECTED")
    void rejectsTamperedToken() {
        String token = validTokenFor("staff-1");
        String tampered = token.substring(0, token.lastIndexOf('.') + 1) + "gia-mao";

        assertThatThrownBy(() -> interceptor.preSend(connectWith("Bearer " + tampered), channel))
                .isInstanceOf(org.springframework.messaging.MessagingException.class);
    }

    // --- token hop le ----------------------------------------------------------

    @Test
    @DisplayName("C7: valid token -> principal is the staffId, NOT the token string")
    void setsTheStaffIdAsPrincipal() {
        Message<?> result = interceptor.preSend(connectWith("Bearer " + validTokenFor("staff-1")), channel);

        assertThat(result).isNotNull();
        assertThat(accessorOf(result).getUser()).isNotNull();
        assertThat(accessorOf(result).getUser().getName())
                .as("sendToUser(staffId, ...) uses the principal name, so it must be the real staffId")
                .isEqualTo("staff-1");
    }

    @Test
    @DisplayName("C7: the principal carries the authority from the role claim")
    void grantsTheRoleFromTheToken() {
        Message<?> result = interceptor.preSend(connectWith("Bearer " + validTokenFor("staff-1")), channel);

        var auth = (org.springframework.security.core.Authentication) accessorOf(result).getUser();
        assertThat(auth.getAuthorities())
                .extracting(Object::toString)
                .contains("ROLE_DOCTOR");
    }

    @Test
    @DisplayName("Non-CONNECT frames pass through (the session is already authenticated)")
    void leavesNonConnectFramesAlone() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setLeaveMutable(true);
        Message<?> send = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThat(interceptor.preSend(send, channel)).isNotNull();
    }
}
