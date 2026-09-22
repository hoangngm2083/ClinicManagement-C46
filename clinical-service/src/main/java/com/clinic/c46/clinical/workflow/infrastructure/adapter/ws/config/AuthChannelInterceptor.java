package com.clinic.c46.clinical.workflow.infrastructure.adapter.ws.config;

import com.clinic.c46.platform.starter.security.JwtTokenVerifier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Authenticates a WebSocket session on the CONNECT frame.
 *
 * <p>The principal MUST come from a verified claim, never from the raw header: this channel pushes
 * {@code QueueItemResponse} (patient medical records) via {@code sendToUser(staffId, ...)}, so
 * trusting the client-supplied string would let anyone read them and act as that doctor.
 * Invalid or expired tokens are rejected at CONNECT.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthChannelInterceptor implements ChannelInterceptor {

    private static final String AUTHORIZATION_HEADER = "Authorization";

    private final JwtTokenVerifier jwtTokenVerifier;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        // Only CONNECT is authenticated; later frames reuse the session principal.
        if (accessor == null || !StompCommand.CONNECT.equals(accessor.getCommand())) {
            return message;
        }

        String authorization = accessor.getFirstNativeHeader(AUTHORIZATION_HEADER);

        JwtTokenVerifier.AuthenticatedUser user = jwtTokenVerifier.verify(authorization)
                .orElseThrow(() -> {
                    log.warn("[AuthChannelInterceptor] Rejecting WebSocket connection: invalid token");
                    return new MessagingException("Unauthorized: invalid or expired token");
                });

        accessor.setUser(new UsernamePasswordAuthenticationToken(
                user.principalId(),   // verified staffId, not the client-supplied string
                null,
                authorities(user.role())));

        log.info("[AuthChannelInterceptor] WebSocket authenticated for staffId: {}", user.principalId());
        return message;
    }

    private static List<GrantedAuthority> authorities(String role) {
        return role == null
                ? List.of()
                : List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
