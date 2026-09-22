package com.clinic.c46.booking.catalog.application.service;

import com.clinic.c46.booking.catalog.application.dto.MedicalPackageExportDTO;
import com.clinic.c46.booking.catalog.application.dto.MedicalPackagesPagedDto;
import com.clinic.c46.booking.catalog.application.port.out.MedicalPackageViewRepository;
import com.clinic.c46.booking.catalog.domain.query.GetAllPackagesQuery;
import com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projection.MedicalPackageView;
import com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projection.MedicalServiceView;
import com.clinic.c46.booking.contract.dto.MedicalPackageDTO;
import com.clinic.c46.platform.starter.helper.PageAndSortHelper;
import com.clinic.c46.platform.starter.helper.SpecificationBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Paging, filtering and mapping of the package list, shared by the query bus and the CSV export. */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MedicalPackageViewReader {

    private final MedicalPackageViewRepository packageRepo;
    private final PageAndSortHelper pageAndSortHelper;
    private final SpecificationBuilder specificationBuilder;

    public MedicalPackagesPagedDto page(GetAllPackagesQuery q) {
        Pageable pageable = pageAndSortHelper.buildPageable(q.page(), q.size(), q.sortBy(), q.sort());

        Specification<MedicalPackageView> searchSpec = specificationBuilder.keyword(q.keyword(),
                List.of("name", "description"));
        Specification<MedicalPackageView> notDeletedSpec = specificationBuilder.notDeleted();

        Page<MedicalPackageView> pageResult = packageRepo.findAll(Specification.allOf(searchSpec, notDeletedSpec),
                pageable);

        return pageAndSortHelper.toPaged(pageResult, view -> MedicalPackageDTO.builder()
                .medicalPackageId(view.getId())
                .name(view.getName())
                .description(view.getDescription())
                .image(view.getImage())
                .price(view.getCurrentPrice())
                .priceVersion(view.getCurrentPriceVersion())
                .build(), MedicalPackagesPagedDto::new);
    }

    public List<MedicalPackageExportDTO> export(GetAllPackagesQuery q) {
        Specification<MedicalPackageView> finalSpec = specificationBuilder.keyword(q.keyword(),
                List.of("name", "description"));

        return packageRepo.findAll(finalSpec).stream()
                .map(view -> {
                    List<MedicalServiceView> services = new ArrayList<>(view.getMedicalServices());
                    return MedicalPackageExportDTO.builder()
                            .id(view.getId())
                            .name(view.getName())
                            .description(view.getDescription())
                            .price(view.getCurrentPrice())
                            .serviceIds(services.stream().map(MedicalServiceView::getId)
                                    .collect(Collectors.joining(",")))
                            .serviceNames(services.stream().map(MedicalServiceView::getName)
                                    .collect(Collectors.joining(",")))
                            .createdAt(view.getCreatedAt())
                            .updatedAt(view.getUpdatedAt())
                            .deletedAt(view.getDeletedAt())
                            .build();
                })
                .collect(Collectors.toList());
    }
}
