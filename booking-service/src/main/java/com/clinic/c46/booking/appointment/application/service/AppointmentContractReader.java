package com.clinic.c46.booking.appointment.application.service;

import com.clinic.c46.booking.catalog.application.dto.PackageSummary;
import com.clinic.c46.booking.catalog.application.port.in.PackageLookup;
import com.clinic.c46.booking.appointment.application.port.out.AppointmentViewRepository;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.AppointmentView;
import com.clinic.c46.booking.contract.dto.AppointmentDetailsDto;
import com.clinic.c46.platform.starter.helper.SpecificationBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Reads appointments in the shape the contract publishes to other contexts; one mapping for every query. */
@Component
@RequiredArgsConstructor
public class AppointmentContractReader {

    private final AppointmentViewRepository appointmentViewRepository;
    private final SpecificationBuilder specificationBuilder;
    private final PackageLookup packageLookup;

    public Optional<AppointmentView> findView(String appointmentId) {
        return appointmentViewRepository.findById(appointmentId);
    }

    public Optional<AppointmentDetailsDto> findByPatientAndDate(String patientId, LocalDate date) {
        Specification<AppointmentView> spec = Specification.allOf(
                specificationBuilder.fieldEquals("patientId", patientId),
                specificationBuilder.fieldEquals("date", date));
        return appointmentViewRepository.findAll(spec).stream().findFirst().map(view -> toContract(view, null));
    }

    /** {@code patientEmail} is null when the caller does not need it. */
    public AppointmentDetailsDto toContract(AppointmentView view, String patientEmail) {
        Optional<PackageSummary> medicalPackage = packageLookup.find(view.getMedicalPackageId());
        Set<AppointmentDetailsDto.ServiceDto> services = medicalPackage.map(PackageSummary::services)
                .orElse(Set.of())
                .stream()
                .map(service -> AppointmentDetailsDto.ServiceDto.builder()
                        .id(service.id())
                        .name(service.name())
                        .build())
                .collect(Collectors.toSet());

        return AppointmentDetailsDto.builder()
                .id(view.getId())
                .patientId(view.getPatientId())
                .patientName(view.getPatientName())
                .patientEmail(patientEmail)
                .shift(view.getShift())
                .date(view.getDate())
                .medicalPackageId(view.getMedicalPackageId())
                .medicalPackageName(medicalPackage.map(PackageSummary::name).orElse(null))
                .snapshotPrice(view.getSnapshotPrice())
                .snapshotPriceVersion(view.getSnapshotPriceVersion())
                .state(view.getState())
                .services(services)
                .build();
    }
}
