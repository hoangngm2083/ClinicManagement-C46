package com.clinic.c46.identity.staff.domain.command;

import com.clinic.c46.identity.staff.domain.enums.Role;
import lombok.Builder;
import org.axonframework.modelling.command.TargetAggregateIdentifier;


/**
 * Creates a staff record.
 *
 * <p>Carries NO password: it would flow into {@code StaffCreatedEvent} and the Axon event store,
 * which is append-only and replayed - a plaintext secret there can never be removed or rotated.
 * The password travels only in {@code CreateAccountCommand} (commands are not stored).
 */
@Builder
public record CreateStaffCommand(@TargetAggregateIdentifier String staffId, String name, String email, String phone,
                                 String description, String image, Role role, String eSignature, String departmentId,
                                 String accountName) {

}
