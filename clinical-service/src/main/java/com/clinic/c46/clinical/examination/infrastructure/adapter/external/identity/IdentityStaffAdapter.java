package com.clinic.c46.clinical.examination.infrastructure.adapter.external.identity;

import com.clinic.c46.clinical.examination.application.port.out.StaffDirectory;
import com.clinic.c46.identity.contract.query.ExistsStaffByIdQuery;
import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

@Component
@RequiredArgsConstructor
public class IdentityStaffAdapter implements StaffDirectory {

    private final QueryGateway queryGateway;

    @Override
    public CompletableFuture<Boolean> exists(String staffId) {
        return queryGateway.query(new ExistsStaffByIdQuery(staffId), ResponseTypes.instanceOf(Boolean.class));
    }
}
