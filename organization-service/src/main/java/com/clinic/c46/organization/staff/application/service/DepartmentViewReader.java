package com.clinic.c46.organization.staff.application.service;

import com.clinic.c46.organization.staff.application.dto.DepartmentDTO;
import com.clinic.c46.organization.staff.application.dto.DepartmentsPagedDTO;
import com.clinic.c46.organization.staff.application.port.out.DepartmentViewRepository;
import com.clinic.c46.organization.staff.domain.query.GetAllDepartmentsQuery;
import com.clinic.c46.organization.staff.infrastructure.adapter.persistence.jpa.projection.DepartmentView;
import com.clinic.c46.platform.starter.helper.PageAndSortHelper;
import com.clinic.c46.platform.starter.helper.SortDirection;
import com.clinic.c46.platform.starter.helper.SpecificationBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class DepartmentViewReader {

    private final DepartmentViewRepository departmentViewRepository;
    private final PageAndSortHelper pageAndSortHelper;
    private final SpecificationBuilder specificationBuilder;

    public DepartmentsPagedDTO page(GetAllDepartmentsQuery query) {
        Pageable pageable = pageAndSortHelper.buildPageable(query.page(), query.size(), "", SortDirection.ASC);
        Specification<DepartmentView> searchSpec = specificationBuilder.keyword(query.keyword(),
                List.of("name", "description"));
        Specification<DepartmentView> notDeletedSpec = specificationBuilder.notDeleted();

        Page<DepartmentView> pageResult = departmentViewRepository.findAll(
                Specification.allOf(searchSpec, notDeletedSpec), pageable);

        return pageAndSortHelper.toPaged(pageResult, view -> DepartmentDTO.builder()
                .id(view.getId())
                .name(view.getName())
                .description(view.getDescription())
                .build(), DepartmentsPagedDTO::new);
    }
}
