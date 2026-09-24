package com.clinic.c46.organization.auth.application.dto;

import com.clinic.c46.organization.contract.enums.Role;

/**
 * @param role the role of the staff member behind the account; null when the account has no staff
 *             link, and therefore no authority
 */
public record AccountInfo(Integer accountId, String accountName, String staffId, Role role) {
}
