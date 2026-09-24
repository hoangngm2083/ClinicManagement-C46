package com.clinic.c46.organization.staff.domain.command;

import com.clinic.c46.organization.contract.enums.Role;
import lombok.Builder;
import org.axonframework.modelling.command.TargetAggregateIdentifier;


/**
 * Creates a staff record.
 *
 * <p>Carries NO password: it would flow into {@code StaffCreatedEvent} and the Axon event store,
 * which is append-only and replayed - a plaintext secret there can never be removed or rotated.
 * The password goes straight to the account service and is on no command. The login name is the email.
 */
@Builder
public record CreateStaffCommand(@TargetAggregateIdentifier String staffId, String name, String email, String phone,
                                 String description, String image, Role role, String eSignature,
                                 String departmentId) {

}
