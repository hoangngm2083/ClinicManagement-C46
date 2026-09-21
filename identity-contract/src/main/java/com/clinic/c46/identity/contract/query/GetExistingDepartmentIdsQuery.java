package com.clinic.c46.identity.contract.query;


import lombok.Builder;

import java.util.Set;

@Builder
public record GetExistingDepartmentIdsQuery(Set<String> departmentIds) {
}
