package com.clinic.c46.organization.staff.infrastructure.adapter.axon.query;


import com.clinic.c46.platform.starter.query.BaseQueryHandler;
import com.clinic.c46.organization.staff.application.dto.DepartmentDTO;
import com.clinic.c46.organization.staff.application.dto.DepartmentsPagedDTO;
import com.clinic.c46.organization.staff.application.service.DepartmentViewReader;
import com.clinic.c46.organization.staff.application.port.out.DepartmentViewRepository;
import com.clinic.c46.organization.staff.domain.query.GetAllDepartmentsQuery;
import com.clinic.c46.organization.staff.domain.query.GetDepartmentByIdQuery;
import com.clinic.c46.organization.staff.infrastructure.adapter.persistence.jpa.projection.DepartmentView;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class DepartmentQueryHandler extends BaseQueryHandler {

    private final DepartmentViewRepository departmentViewRepository;
    private final DepartmentViewReader departmentViewReader;


    @QueryHandler
    public DepartmentsPagedDTO handle(GetAllDepartmentsQuery query) {
        return departmentViewReader.page(query);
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
}
