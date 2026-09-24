package com.clinic.c46.organization.staff.application.port.in;

import com.clinic.c46.organization.contract.enums.Role;

import java.util.Optional;

/**
 * The role a staff member holds.
 *
 * <p>The auth area asks this when it mints a token: a role belongs to the person, not to their
 * login, so this is the only place it can come from. Two areas of one service, so it is a direct
 * call and not a trip around the bus.
 */
public interface StaffRoles {

    /** Empty when there is no such staff member, or they have been deleted. */
    Optional<Role> roleOf(String staffId);
}
