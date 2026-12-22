package com.clinic.c46.clinical.examination.infrastructure.adapter.external.organization;

import com.clinic.c46.clinical.examination.application.port.out.StaffDirectory;
import com.clinic.c46.organization.contract.query.ExistsStaffByIdQuery;
import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/** Named after its area: Spring refuses two unnamed beans with one class name. */
@Component
@RequiredArgsConstructor
public class ExaminationStaffAdapter implements StaffDirectory {

    private final QueryGateway queryGateway;

    @Override
    public CompletableFuture<Boolean> exists(String staffId) {
        return queryGateway.query(new ExistsStaffByIdQuery(staffId), ResponseTypes.instanceOf(Boolean.class));
    }
}
