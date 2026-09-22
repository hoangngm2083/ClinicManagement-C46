package com.clinic.c46.platform.starter.security;

import com.clinic.c46.platform.starter.security.JwtTokenVerifier.AuthenticatedUser;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.messaging.InterceptorChain;
import org.axonframework.messaging.Message;
import org.axonframework.messaging.MessageHandlerInterceptor;
import org.axonframework.messaging.MetaData;
import org.axonframework.messaging.unitofwork.UnitOfWork;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

/**
 * Rebuilds the caller's {@code Authentication} on the thread that handles a command or query, from the metadata
 * {@link CallerMetadataDispatchInterceptor} put on it.
 *
 * <p>This is what lets {@code @PreAuthorize} and row-level rules work on a handler: without it the handler thread
 * sees nobody, because a {@code SecurityContext} does not cross a thread, let alone a gRPC hop to another service.
 *
 * <p>A message with no actor metadata leaves the context untouched — it came from somewhere that does not stamp
 * identity, and a guarded handler must refuse it rather than guess.
 */
@Slf4j
public class CallerAuthenticationInterceptor implements MessageHandlerInterceptor<Message<?>> {

    @Override
    public Object handle(UnitOfWork<? extends Message<?>> unitOfWork, InterceptorChain interceptorChain)
            throws Exception {

        Authentication caller = authenticationFrom(unitOfWork.getMessage()
                .getMetaData());

        if (caller == null) {
            return interceptorChain.proceed();
        }

        // Restore rather than clear: an in-process dispatch runs on the caller's own thread, whose context is
        // the HTTP request's and must survive this message.
        SecurityContext previous = SecurityContextHolder.getContext();
        try {
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(caller);
            SecurityContextHolder.setContext(context);

            return interceptorChain.proceed();
        } finally {
            SecurityContextHolder.setContext(previous);
        }
    }

    private static Authentication authenticationFrom(MetaData metaData) {
        Object actor = metaData.get(MessageAuth.ACTOR);

        if (MessageAuth.ACTOR_SYSTEM.equals(actor)) {
            return new UsernamePasswordAuthenticationToken(SystemCaller.INSTANCE, null,
                    List.of(new SimpleGrantedAuthority(MessageAuth.SYSTEM_AUTHORITY)));
        }
        if (!MessageAuth.ACTOR_USER.equals(actor)) {
            return null;
        }

        String role = string(metaData, MessageAuth.ROLE);
        AuthenticatedUser user = new AuthenticatedUser(string(metaData, MessageAuth.USER_ID),
                string(metaData, MessageAuth.ACCOUNT_ID), string(metaData, MessageAuth.STAFF_ID), role);

        return new UsernamePasswordAuthenticationToken(user, null, authorities(role));
    }

    /** Tokens carry a bare role name; hasRole() expects the ROLE_ prefix. */
    private static List<GrantedAuthority> authorities(String role) {
        return role == null || role.isBlank()
                ? List.of()
                : List.of(new SimpleGrantedAuthority(role.startsWith("ROLE_") ? role : "ROLE_" + role));
    }

    private static String string(MetaData metaData, String key) {
        Object value = metaData.get(key);
        return value == null ? null : value.toString();
    }
}
