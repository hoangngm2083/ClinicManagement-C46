package com.clinic.c46.organization.auth.infrastructure.adapter.rest.dto;

import com.clinic.c46.organization.contract.enums.Role;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccountInfoResponse {
    private Integer accountId;
    private String accountName;
    private String staffId;
    /** Comes from the staff record, not from the account. */
    private Role role;
}
