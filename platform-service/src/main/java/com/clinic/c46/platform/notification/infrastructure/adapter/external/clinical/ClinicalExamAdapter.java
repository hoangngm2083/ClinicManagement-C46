package com.clinic.c46.platform.notification.infrastructure.adapter.external.clinical;

import com.clinic.c46.clinical.contract.dto.ExamDetailsDto;
import com.clinic.c46.clinical.contract.query.GetExamDetailsByIdQuery;
import com.clinic.c46.platform.notification.application.port.out.ExamLookup;
import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class ClinicalExamAdapter implements ExamLookup {

    private final QueryGateway queryGateway;

    @Override
    public Optional<ExamDetailsDto> findDetailsById(String examinationId) {
        return queryGateway.query(new GetExamDetailsByIdQuery(examinationId),
                        ResponseTypes.optionalInstanceOf(ExamDetailsDto.class))
                .join();
    }
}
