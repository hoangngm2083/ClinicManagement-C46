package com.clinic.c46.platform.starter.security;

/**
 * Headers the gateway uses to forward a verified identity to a service.
 *
 * <p>The gateway removes any client-supplied copy from every request it forwards, public paths included, before
 * setting its own, so a service may trust these names and only these. What that trust rests on is that the gateway
 * is the only way in: a service reachable directly on its own port can be told anything. The gateway keeps its own
 * copy of the constants because it does not depend on this starter — changing a name here means changing it there
 * too.
 *
 * <p>These carry an identity over HTTP only. Once inside, a command or query carries it on to the next service as
 * Axon metadata instead; see {@link MessageAuth}.
 */
public final class AuthHeaders {

    public static final String USER_ID = "X-Auth-User-Id";
    public static final String ACCOUNT_ID = "X-Auth-Account-Id";
    public static final String STAFF_ID = "X-Auth-Staff-Id";
    public static final String ROLE = "X-Auth-Role";

    private AuthHeaders() {
    }
}
