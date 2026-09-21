package com.clinic.c46.identity.staff.domain.event;

import com.clinic.c46.identity.staff.domain.enums.Role;
import lombok.Builder;


/**
 * A new staff member was created.
 *
 * <p>Carries NO password: the event store is append-only and replayed, so a plaintext secret here
 * could never be removed or rotated. {@code accountName} stays - it is not a secret and the read
 * model needs it.
 */
@Builder
public record StaffCreatedEvent(String staffId, String name, String email, String phone, String description,
                                String image, Role role, String eSignature, String departmentId,
                                String accountName) {
}
