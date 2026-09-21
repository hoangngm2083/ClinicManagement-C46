package com.clinic.c46.identity.staff.application.handler.query;


import com.clinic.c46.platform.starter.helper.PageAndSortHelper;
import com.clinic.c46.platform.starter.helper.SortDirection;
import com.clinic.c46.platform.starter.helper.SpecificationBuilder;
import com.clinic.c46.platform.starter.query.BaseQueryHandler;
import com.clinic.c46.identity.contract.query.GetIdOfAllDepartmentQuery;
import com.clinic.c46.identity.staff.application.dto.DepartmentDTO;
import com.clinic.c46.identity.staff.application.dto.DepartmentsPagedDTO;
import com.clinic.c46.identity.staff.application.repository.DepartmentViewRepository;
import com.clinic.c46.identity.staff.domain.query.GetAllDepartmentsQuery;
import com.clinic.c46.identity.staff.domain.query.GetDepartmentByIdQuery;
import com.clinic.c46.identity.staff.domain.view.DepartmentView;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import com.clinic.c46.identity.contract.query.GetExistingDepartmentIdsQuery;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DepartmentQueryHandler extends BaseQueryHandler {

    private final DepartmentViewRepository departmentViewRepository;
    private final PageAndSortHelper pageAndSortHelper;
    private final SpecificationBuilder specificationBuilder;


    @QueryHandler
    public DepartmentsPagedDTO handle(GetAllDepartmentsQuery query) {

        Pageable pageable = pageAndSortHelper.buildPageable(query.page(), query.size(), "", SortDirection.ASC);
        Specification<DepartmentView> searchSpec = specificationBuilder.keyword(query.keyword(),
                List.of("name", "description"));

        Specification<DepartmentView> notDeletedSpec = specificationBuilder.notDeleted();

        Specification<DepartmentView> finalSpec = Specification.allOf(searchSpec, notDeletedSpec);

        Page<DepartmentView> pageResult = departmentViewRepository.findAll(finalSpec, pageable);

        return pageAndSortHelper.toPaged(pageResult, view -> DepartmentDTO.builder()
                .id(view.getId())
                .name(view.getName())
                .description(view.getDescription())
                .build(), DepartmentsPagedDTO::new);
    }

    @QueryHandler
    public DepartmentDTO handle(GetDepartmentByIdQuery query) {
        return departmentViewRepository.findById(query.departmentId())
                .map(departmentView -> DepartmentDTO.builder()
                        .id(departmentView.getId())
                        .description(departmentView.getDescription())
                        .name(departmentView.getName())
                        .build())
                .orElse(null);
    }

    @QueryHandler
    public List<String> handle(GetIdOfAllDepartmentQuery query) {
        return departmentViewRepository.findAll()
                .stream()
                .map(DepartmentView::getId)
                .toList();
    }

    @QueryHandler
    public List<String> handle(GetExistingDepartmentIdsQuery query) {
        Set<String> requestedIds = query.departmentIds();
        if (requestedIds == null || requestedIds.isEmpty()) {
            return List.of();
        }
        
        return departmentViewRepository.findAllById(requestedIds).stream()
                .map(DepartmentView::getId)
                .toList();
    }

    @QueryHandler
    public Boolean handle(com.clinic.c46.identity.contract.query.ExistsDepartmentByIdQuery query) {
        return departmentViewRepository.existsById(query.departmentId());
    }
}
