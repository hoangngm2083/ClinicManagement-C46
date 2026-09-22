package com.clinic.c46.platform.starter.security;

/**
 * The principal of a message no person asked for — a scheduler, a saga, an event handler.
 *
 * <p>A distinct type rather than {@code null} so a rule can say "this is the system" out loud instead of reading
 * an absent identity as one.
 */
public final class SystemCaller {

    public static final SystemCaller INSTANCE = new SystemCaller();

    private SystemCaller() {
    }

    @Override
    public String toString() {
        return MessageAuth.ACTOR_SYSTEM;
    }
}
