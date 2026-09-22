package com.clinic.c46.platform.starter.security;

import com.clinic.c46.platform.starter.security.JwtTokenVerifier.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.Message;
import org.axonframework.messaging.MessageDispatchInterceptor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * Stamps every outgoing command and query with who is asking.
 *
 * <p>Registered on the command and query bus only — see {@link MessageAuth} for why events are left alone.
 *
 * <p>Every message gets an actor, never none: a message with no metadata at all would be indistinguishable from
 * one whose sender simply has no interceptor, and the receiving side has to be able to tell those apart to fail
 * closed on the second.
 */
@RequiredArgsConstructor
public class CallerMetadataDispatchInterceptor implements MessageDispatchInterceptor<Message<?>> {

    private final CallerContext callerContext;

    @Override
    public BiFunction<Integer, Message<?>, Message<?>> handle(List<? extends Message<?>> messages) {
        return (index, message) -> message.andMetaData(callerMetaData());
    }

    private Map<String, String> callerMetaData() {
        return callerContext.current()
                .map(CallerMetadataDispatchInterceptor::userMetaData)
                .orElseGet(() -> Map.of(MessageAuth.ACTOR, MessageAuth.ACTOR_SYSTEM));
    }

    private static Map<String, String> userMetaData(AuthenticatedUser caller) {
        // HashMap, not Map.of: every field but the user id may legitimately be absent.
        Map<String, String> metaData = new HashMap<>();
        metaData.put(MessageAuth.ACTOR, MessageAuth.ACTOR_USER);
        metaData.put(MessageAuth.USER_ID, caller.accountName());
        putIfPresent(metaData, MessageAuth.ACCOUNT_ID, caller.accountId());
        putIfPresent(metaData, MessageAuth.STAFF_ID, caller.staffId());
        putIfPresent(metaData, MessageAuth.ROLE, caller.role());
        return metaData;
    }

    private static void putIfPresent(Map<String, String> metaData, String key, String value) {
        if (value != null && !value.isBlank()) {
            metaData.put(key, value);
        }
    }
}
