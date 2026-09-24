package com.clinic.c46.clinical.workflow.infrastructure.adapter.external.organization;

import com.clinic.c46.clinical.workflow.application.port.out.StaffDirectory;
import com.clinic.c46.organization.contract.query.ExistsStaffByIdQuery;
import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OrganizationStaffAdapter implements StaffDirectory {

    private final QueryGateway queryGateway;

    @Override
    public boolean exists(String staffId) {
        return queryGateway.query(new ExistsStaffByIdQuery(staffId), ResponseTypes.instanceOf(Boolean.class))
                .join();
    }
}
