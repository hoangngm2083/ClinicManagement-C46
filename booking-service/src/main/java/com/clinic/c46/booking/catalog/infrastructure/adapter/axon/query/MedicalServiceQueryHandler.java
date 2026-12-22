package com.clinic.c46.booking.catalog.infrastructure.adapter.axon.query;

import com.clinic.c46.platform.starter.query.BaseQueryHandler;
import com.clinic.c46.booking.catalog.domain.query.ExistsServiceByIdQuery;
import com.clinic.c46.booking.catalog.application.dto.MedicalServiceDetailsDTO;
import com.clinic.c46.booking.catalog.application.dto.MedicalServicesPagedDto;
import com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projection.MedicalServiceView;
import com.clinic.c46.booking.catalog.application.service.MedicalServiceViewReader;
import com.clinic.c46.booking.catalog.application.port.out.MedicalServiceViewRepository;
import com.clinic.c46.booking.catalog.domain.query.GetExistingMedicalServiceIdsQuery;
import com.clinic.c46.booking.catalog.domain.query.GetAllMedicalServicesQuery;
import com.clinic.c46.booking.catalog.domain.query.GetMedicalServiceByIdQuery;
import com.clinic.c46.booking.catalog.application.dto.MedicalServiceExportDTO;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@org.springframework.transaction.annotation.Transactional(readOnly = true)
public class MedicalServiceQueryHandler extends BaseQueryHandler {

    private final MedicalServiceViewRepository serviceRepo;
    private final MedicalServiceViewReader viewReader;

    @QueryHandler
    public MedicalServicesPagedDto handle(GetAllMedicalServicesQuery query) {
        return viewReader.page(query);
    }

    @QueryHandler
    public List<MedicalServiceExportDTO> handleExport(GetAllMedicalServicesQuery query) {
        return viewReader.export(query);
    }

    @QueryHandler
    public Optional<MedicalServiceDetailsDTO> handle(GetMedicalServiceByIdQuery q) {
        return serviceRepo.findById(q.medicalServiceId())
                .map(view -> MedicalServiceDetailsDTO.builder()
                        .medicalServiceId(view.getId())
                        .name(view.getName())
                        .processingPriority(view.getProcessingPriority())
                        .description(view.getDescription())
                        .departmentId(view.getDepartmentId())
                        .departmentName(view.getDepartmentName())
                        .formTemplate(view.getFormTemplate())
                        .build());
    }

    @QueryHandler
    public Boolean handle(ExistsServiceByIdQuery query) {
        return serviceRepo.existsById(query.serviceId());
    }

    @QueryHandler
    public List<String> handle(GetExistingMedicalServiceIdsQuery query) {
        if (query.serviceIds() == null || query.serviceIds().isEmpty()) {
            return List.of();
        }

        return serviceRepo.findAllById(query.serviceIds()).stream()
                .map(MedicalServiceView::getId)
                .toList();
    }

}
