package com.clinic.c46.booking.appointment.application.service;

import com.clinic.c46.booking.catalog.application.dto.PackageSummary;
import com.clinic.c46.booking.catalog.application.port.in.PackageLookup;
import com.clinic.c46.booking.appointment.application.dto.AppointmentDetailsDto;
import com.clinic.c46.booking.appointment.application.dto.AppointmentDto;
import com.clinic.c46.booking.appointment.application.dto.AppointmentSearchCriteria;
import com.clinic.c46.booking.appointment.application.dto.ServiceDto;
import com.clinic.c46.booking.appointment.application.port.in.AppointmentReadService;
import com.clinic.c46.booking.appointment.application.port.out.AppointmentViewRepository;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.AppointmentView;
import com.clinic.c46.platform.starter.helper.PageAndSortHelper;
import com.clinic.c46.platform.starter.helper.SortDirection;
import com.clinic.c46.platform.starter.helper.SpecificationBuilder;
import com.clinic.c46.platform.starter.web.BasePagedResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AppointmentReadServiceImpl implements AppointmentReadService {

    private final AppointmentViewRepository appointmentViewRepository;
    private final PackageLookup packageLookup;
    private final PageAndSortHelper pageAndSortHelper;
    private final SpecificationBuilder specificationBuilder;

    @Override
    public BasePagedResponse<AppointmentDto> search(AppointmentSearchCriteria criteria) {
        Pageable pageable = pageAndSortHelper.buildPageable(criteria.page(), criteria.size(), criteria.sortBy(),
                SortDirection.valueOf(criteria.sort()));

        Specification<AppointmentView> specKeyword = specificationBuilder.keyword(criteria.keyword(),
                List.of("patientName"));
        Specification<AppointmentView> specState = criteria.state() != null
                ? specificationBuilder.fieldEquals("state", criteria.state())
                : null;
        Specification<AppointmentView> specDate = specificationBuilder.fromTo("date", LocalDate.class,
                criteria.dateFrom(), criteria.dateTo());

        Page<AppointmentView> pageResult = appointmentViewRepository.findAll(
                Specification.allOf(specKeyword).and(specState).and(specDate), pageable);

        Map<String, String> packageNames = packageLookup
                .findAllByIds(pageResult.stream().map(AppointmentView::getMedicalPackageId).collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(PackageSummary::id, PackageSummary::name));

        return pageAndSortHelper.toPaged(pageResult,
                view -> toListItem(view, packageNames.get(view.getMedicalPackageId())), BasePagedResponse::new);
    }

    @Override
    public Optional<AppointmentDetailsDto> findById(String appointmentId) {
        return appointmentViewRepository.findById(appointmentId).map(this::toDetails);
    }

    private AppointmentDto toListItem(AppointmentView view, String packageName) {
        return AppointmentDto.builder()
                .id(view.getId())
                .patientId(view.getPatientId())
                .patientName(view.getPatientName())
                .shift(view.getShift())
                .date(view.getDate())
                .medicalPackageId(view.getMedicalPackageId())
                .medicalPackageName(packageName)
                .snapshotPrice(view.getSnapshotPrice())
                .snapshotPriceVersion(view.getSnapshotPriceVersion())
                .state(view.getState())
                .createdAt(view.getCreatedAt())
                .updatedAt(view.getUpdatedAt())
                .build();
    }

    private AppointmentDetailsDto toDetails(AppointmentView view) {
        Optional<PackageSummary> medicalPackage = packageLookup.find(view.getMedicalPackageId());
        Set<ServiceDto> services = medicalPackage.map(PackageSummary::services).orElse(Set.of()).stream()
                .map(service -> ServiceDto.builder().id(service.id()).name(service.name()).build())
                .collect(Collectors.toSet());
        return AppointmentDetailsDto.builder()
                .id(view.getId())
                .patientId(view.getPatientId())
                .patientName(view.getPatientName())
                .shift(view.getShift())
                .date(view.getDate())
                .medicalPackageId(view.getMedicalPackageId())
                .medicalPackageName(medicalPackage.map(PackageSummary::name).orElse(null))
                .snapshotPrice(view.getSnapshotPrice())
                .snapshotPriceVersion(view.getSnapshotPriceVersion())
                .state(view.getState())
                .createdAt(view.getCreatedAt())
                .updatedAt(view.getUpdatedAt())
                .services(services)
                .build();
    }
}
