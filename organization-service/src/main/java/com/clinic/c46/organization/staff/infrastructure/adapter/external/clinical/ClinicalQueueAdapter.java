package com.clinic.c46.organization.staff.infrastructure.adapter.external.clinical;

import com.clinic.c46.clinical.contract.query.GetQueueSizeQuery;
import com.clinic.c46.organization.staff.application.port.out.DepartmentQueues;
import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class ClinicalQueueAdapter implements DepartmentQueues {

    private final QueryGateway queryGateway;

    @Override
    public Optional<Long> sizeOf(String departmentId) {
        return queryGateway.query(new GetQueueSizeQuery(departmentId), ResponseTypes.optionalInstanceOf(Long.class))
                .join();
    }
}
