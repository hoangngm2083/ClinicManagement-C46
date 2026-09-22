package com.clinic.c46.booking.appointment.infrastructure.adapter.axon.query;

import com.clinic.c46.booking.appointment.application.port.out.MedicalPackageRepViewRepository;
import com.clinic.c46.booking.appointment.domain.query.ExistsMedicalPackageByIdQuery;
import com.clinic.c46.platform.starter.query.BaseQueryHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class MedicalPackageRepQueryHandler extends BaseQueryHandler {

    private final MedicalPackageRepViewRepository medicalPackageRepository;

    @QueryHandler
    public Boolean handle(ExistsMedicalPackageByIdQuery query) {
        return medicalPackageRepository.existsById(query.medicalPackageId());
    }
}
