package com.clinic.c46.booking.catalog.infrastructure.adapter.external.organization;

import com.clinic.c46.booking.catalog.application.port.out.DepartmentDirectory;
import com.clinic.c46.organization.contract.query.GetExistingDepartmentIdsQuery;
import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
@RequiredArgsConstructor
public class OrganizationDepartmentAdapter implements DepartmentDirectory {

    private final QueryGateway queryGateway;

    @Override
    public Set<String> existingIds(Set<String> departmentIds) {
        return Set.copyOf(queryGateway.query(GetExistingDepartmentIdsQuery.builder()
                        .departmentIds(departmentIds)
                        .build(), ResponseTypes.multipleInstancesOf(String.class))
                .join());
    }
}
