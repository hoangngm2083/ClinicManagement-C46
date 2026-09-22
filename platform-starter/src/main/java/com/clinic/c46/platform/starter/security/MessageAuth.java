package com.clinic.c46.platform.starter.security;

/**
 * The metadata keys that carry who is asking, from the service that dispatches a command or query to the service
 * that handles it.
 *
 * <p>Needed because {@code SecurityContextHolder} is thread-bound and a message is handled on another thread, in
 * another process. Identity travels as data on the message; the receiving side rebuilds an {@code Authentication}
 * from it ({@link CallerAuthenticationInterceptor}).
 *
 * <p>What travels is the identity, not the token: a service that only has to know who is asking has no business
 * holding a credential it could replay. A consumer that must validate a token for itself needs a different
 * mechanism, deliberately.
 *
 * <p><b>Commands and queries only.</b> An event says something already happened and is replayed years later to
 * whoever is listening; authorizing an event handler against the identity of whoever once caused it would make a
 * replay behave differently from the original. Axon's default correlation data does not copy these keys into
 * events, so nothing leaks into the event store.
 */
public final class MessageAuth {

    /** Present on every intercepted message: {@link #ACTOR_USER} or {@link #ACTOR_SYSTEM}. */
    public static final String ACTOR = "auth-actor";

    /** A person is behind this message; the other keys describe them. */
    public static final String ACTOR_USER = "user";

    /** No person is behind this message: a scheduler, a saga, an event handler acting on the service's own behalf. */
    public static final String ACTOR_SYSTEM = "system";

    public static final String USER_ID = "auth-user-id";
    public static final String ACCOUNT_ID = "auth-account-id";
    public static final String STAFF_ID = "auth-staff-id";
    public static final String ROLE = "auth-role";

    /** Authority given to a system caller; a read model may widen for it, a user endpoint must not accept it. */
    public static final String SYSTEM_AUTHORITY = "ROLE_SYSTEM";

    private MessageAuth() {
    }
}
