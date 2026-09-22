package com.clinic.c46.platform.starter.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.clinic.c46.platform.starter.security.JwtTokenVerifier.AuthenticatedUser;
import java.util.List;
import java.util.Optional;
import org.axonframework.commandhandling.GenericCommandMessage;
import org.axonframework.messaging.InterceptorChain;
import org.axonframework.messaging.Message;
import org.axonframework.messaging.unitofwork.DefaultUnitOfWork;
import org.axonframework.messaging.unitofwork.UnitOfWork;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Identity has to survive the hop from the service that dispatches a command or query to the one that handles it.
 *
 * <p>It cannot ride the thread: the handler runs on another one, usually in another process. These two
 * interceptors are the only thing between a {@code @PreAuthorize} that works and one that silently sees nobody.
 */
class MessageAuthPropagationTest {

    private final CallerAuthenticationInterceptor inbound = new CallerAuthenticationInterceptor();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private static Message<?> stampedBy(CallerContext callerContext) {
        Message<?> command = new GenericCommandMessage<>("do-something");
        return new CallerMetadataDispatchInterceptor(callerContext).handle(List.of(command))
                .apply(0, command);
    }

    private static CallerContext caller(AuthenticatedUser user) {
        CallerContext callerContext = mock(CallerContext.class);
        when(callerContext.current()).thenReturn(Optional.ofNullable(user));
        return callerContext;
    }

    private Authentication authenticationSeenByHandler(Message<?> message) throws Exception {
        UnitOfWork<Message<?>> unitOfWork = DefaultUnitOfWork.startAndGet(message);
        InterceptorChain chain = () -> SecurityContextHolder.getContext().getAuthentication();
        try {
            return (Authentication) inbound.handle(unitOfWork, chain);
        } finally {
            unitOfWork.rollback();
        }
    }

    @Test
    @DisplayName("A person dispatching a command is the person the handler authorizes")
    void aUserTravelsWithTheMessage() throws Exception {
        Message<?> message = stampedBy(caller(new AuthenticatedUser("bsa", "1", "staff-1", "DOCTOR")));

        assertThat(message.getMetaData()).containsEntry(MessageAuth.ACTOR, MessageAuth.ACTOR_USER)
                .containsEntry(MessageAuth.USER_ID, "bsa")
                .containsEntry(MessageAuth.ACCOUNT_ID, "1")
                .containsEntry(MessageAuth.STAFF_ID, "staff-1")
                .containsEntry(MessageAuth.ROLE, "DOCTOR");

        Authentication seen = authenticationSeenByHandler(message);

        assertThat(seen.getPrincipal()).isEqualTo(new AuthenticatedUser("bsa", "1", "staff-1", "DOCTOR"));
        assertThat(seen.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_DOCTOR");
    }

    @Test
    @DisplayName("A message with no person behind it is marked system, not left unmarked")
    void systemCallsAreMarkedExplicitly() throws Exception {
        Message<?> message = stampedBy(caller(null));

        assertThat(message.getMetaData()).containsEntry(MessageAuth.ACTOR, MessageAuth.ACTOR_SYSTEM)
                .doesNotContainKeys(MessageAuth.USER_ID, MessageAuth.STAFF_ID, MessageAuth.ROLE);

        Authentication seen = authenticationSeenByHandler(message);

        assertThat(seen.getPrincipal()).isEqualTo(SystemCaller.INSTANCE);
        assertThat(seen.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly(MessageAuth.SYSTEM_AUTHORITY);
    }

    @Test
    @DisplayName("A message from a sender that stamps nothing stays anonymous, so a guarded handler refuses it")
    void anUnstampedMessageIsNobody() throws Exception {
        assertThat(authenticationSeenByHandler(new GenericCommandMessage<>("do-something"))).isNull();
    }

    @Test
    @DisplayName("The context of the dispatching thread survives an in-process handler")
    void restoresThePreviousContextInsteadOfClearingIt() throws Exception {
        Authentication httpRequest = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                new AuthenticatedUser("le-tan", "2", "staff-2", "RECEPTIONIST"), null, List.of());
        SecurityContextHolder.getContext().setAuthentication(httpRequest);

        authenticationSeenByHandler(stampedBy(caller(null)));

        assertThat(SecurityContextHolder.getContext().getAuthentication())
                .as("an in-process dispatch runs on the caller's own thread")
                .isSameAs(httpRequest);
    }
}
