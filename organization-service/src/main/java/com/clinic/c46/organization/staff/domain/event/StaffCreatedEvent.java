package com.clinic.c46.organization.staff.domain.event;

import com.clinic.c46.organization.contract.enums.Role;
import lombok.Builder;


/**
 * A new staff member was created.
 *
 * <p>Carries NO password: the event store is append-only and replayed, so a plaintext secret here
 * could never be removed or rotated. The email is also the login name of the account.
 */
@Builder
public record StaffCreatedEvent(String staffId, String name, String email, String phone, String description,
                                String image, Role role, String eSignature, String departmentId) {
}
