package com.clinic.c46.booking.catalog.application.service;

import com.clinic.c46.booking.catalog.application.dto.MedicalServiceDTO;
import com.clinic.c46.booking.catalog.application.dto.MedicalServiceExportDTO;
import com.clinic.c46.booking.catalog.application.dto.MedicalServicesPagedDto;
import com.clinic.c46.booking.catalog.application.port.out.MedicalPackageViewRepository;
import com.clinic.c46.booking.catalog.application.port.out.MedicalServiceViewRepository;
import com.clinic.c46.booking.catalog.domain.query.GetAllMedicalServicesQuery;
import com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projection.MedicalServiceView;
import com.clinic.c46.platform.starter.helper.PageAndSortHelper;
import com.clinic.c46.platform.starter.helper.SpecificationBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/** Paging, filtering and mapping of the service list, shared by the query bus and the CSV export. */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MedicalServiceViewReader {

    private final MedicalServiceViewRepository serviceRepo;
    private final MedicalPackageViewRepository packageRepo;
    private final SpecificationBuilder specBuilder;
    private final PageAndSortHelper pageHelper;

    @Value("${app.page-size}")
    private int pageSize = 10;

    public MedicalServicesPagedDto page(GetAllMedicalServicesQuery query) {
        var pageable = pageHelper.buildPageable(query.page(), pageSize, null, null);

        Specification<MedicalServiceView> spec = specBuilder.notDeleted();
        spec = spec.and(restrictToPackage(query.medicalPackageId()));
        spec = spec.and(specBuilder.keyword(query.keyword(), List.of("name", "description", "departmentName")));

        Page<MedicalServiceView> pageResult = serviceRepo.findAll(spec, pageable);

        return pageHelper.toPaged(pageResult, view -> MedicalServiceDTO.builder()
                .medicalServiceId(view.getId())
                .name(view.getName())
                .departmentId(view.getDepartmentId())
                .departmentName(view.getDepartmentName())
                .processingPriority(view.getProcessingPriority())
                .description(view.getDescription())
                .build(), MedicalServicesPagedDto::new);
    }

    public List<MedicalServiceExportDTO> export(GetAllMedicalServicesQuery query) {
        Specification<MedicalServiceView> spec = Specification.where(null);
        spec = spec.and(restrictToPackage(query.medicalPackageId()));
        spec = spec.and(specBuilder.keyword(query.keyword(), List.of("name", "description", "departmentName")));

        return serviceRepo.findAll(spec).stream()
                .map(view -> MedicalServiceExportDTO.builder()
                        .id(view.getId())
                        .name(view.getName())
                        .description(view.getDescription())
                        .departmentName(view.getDepartmentName())
                        .departmentId(view.getDepartmentId())
                        .processingPriority(view.getProcessingPriority())
                        .formTemplate(view.getFormTemplate() != null ? view.getFormTemplate().toString() : null)
                        .createdAt(view.getCreatedAt())
                        .updatedAt(view.getUpdatedAt())
                        .deletedAt(view.getDeletedAt())
                        .build())
                .collect(Collectors.toList());
    }

    /** An unknown package matches no service, a blank one does not restrict. */
    private Specification<MedicalServiceView> restrictToPackage(String medicalPackageId) {
        if (medicalPackageId == null || medicalPackageId.isBlank()) {
            return Specification.where(null);
        }
        var serviceIds = packageRepo.findById(medicalPackageId)
                .map(medicalPackage -> medicalPackage.getMedicalServices().stream()
                        .map(MedicalServiceView::getId)
                        .toList())
                .orElse(List.<String>of());
        return specBuilder.in("id", serviceIds);
    }
}
