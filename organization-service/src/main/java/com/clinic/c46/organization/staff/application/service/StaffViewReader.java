package com.clinic.c46.organization.staff.application.service;

import com.clinic.c46.organization.contract.enums.Role;
import com.clinic.c46.organization.staff.application.dto.StaffDto;
import com.clinic.c46.organization.staff.application.dto.StaffsPagedDTO;
import com.clinic.c46.organization.staff.application.port.out.DepartmentViewRepository;
import com.clinic.c46.organization.staff.application.port.out.StaffViewRepository;
import com.clinic.c46.organization.staff.domain.query.GetAllStaffQuery;
import com.clinic.c46.organization.staff.infrastructure.adapter.persistence.jpa.projection.DepartmentView;
import com.clinic.c46.organization.staff.infrastructure.adapter.persistence.jpa.projection.StaffView;
import com.clinic.c46.platform.starter.helper.PageAndSortHelper;
import com.clinic.c46.platform.starter.helper.SpecificationBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class StaffViewReader {

    private final StaffViewRepository staffViewRepository;
    private final DepartmentViewRepository departmentViewRepository;
    private final PageAndSortHelper pageAndSortHelper;
    private final SpecificationBuilder specificationBuilder;

    public StaffsPagedDTO page(GetAllStaffQuery q) {
        Pageable pageable = pageAndSortHelper.buildPageable(q.page(), q.size(), q.sortBy(), q.sort());

        Specification<StaffView> keyword = specificationBuilder.keyword(q.keyword(), List.of("name", "description"));
        Specification<StaffView> department = specificationBuilder.fieldEquals("departmentId", q.departmentId());
        Specification<StaffView> role = specificationBuilder.fieldEquals("role",
                q.role() == null ? null : Role.findByCode(q.role()));
        Specification<StaffView> notDeleted = (root, query, cb) -> cb.isNull(root.get("deletedAt"));

        Page<StaffView> pageResult = staffViewRepository.findAll(
                Specification.allOf(keyword).and(department).and(role).and(notDeleted), pageable);

        return pageAndSortHelper.toPaged(pageResult, this::toDto, StaffsPagedDTO::new);
    }

    public List<String> idsOfAllStaff() {
        Specification<StaffView> notDeleted = specificationBuilder.notDeleted();
        return staffViewRepository.findAll(notDeleted).stream().map(StaffView::getId).toList();
    }

    public StaffDto toDto(StaffView view) {
        return StaffDto.builder()
                .name(view.getName())
                .description(view.getDescription())
                .image(view.getImage())
                .id(view.getId())
                .email(view.getEmail())
                .eSignature(view.getESignature())
                .departmentId(view.getDepartmentId())
                .departmentName(departmentName(view.getDepartmentId()))
                .phone(view.getPhone())
                .role(view.getRole().getCode())
                .build();
    }

    private String departmentName(String departmentId) {
        if (departmentId == null) {
            return null;
        }
        return departmentViewRepository.findById(departmentId).map(DepartmentView::getName).orElse(null);
    }
}
