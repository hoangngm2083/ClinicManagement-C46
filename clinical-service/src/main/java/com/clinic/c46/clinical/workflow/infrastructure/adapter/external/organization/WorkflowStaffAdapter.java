package com.clinic.c46.clinical.workflow.infrastructure.adapter.external.organization;

import com.clinic.c46.clinical.workflow.application.port.out.StaffDirectory;
import com.clinic.c46.organization.contract.query.ExistsStaffByIdQuery;
import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;

/** Named after its area: Spring refuses two unnamed beans with one class name. */
@Component
@RequiredArgsConstructor
public class WorkflowStaffAdapter implements StaffDirectory {

    private final QueryGateway queryGateway;

    @Override
    public boolean existsNow(String staffId) {
        return Boolean.TRUE.equals(queryGateway.query(new ExistsStaffByIdQuery(staffId),
                ResponseTypes.instanceOf(Boolean.class)).join());
    }
}
