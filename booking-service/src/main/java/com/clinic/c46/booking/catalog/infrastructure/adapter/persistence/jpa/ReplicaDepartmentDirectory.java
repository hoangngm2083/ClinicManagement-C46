package com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa;

import com.clinic.c46.booking.catalog.application.port.out.DepartmentDirectory;
import com.clinic.c46.booking.catalog.application.port.out.DepartmentViewRepRepository;
import com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projection.DepartmentViewRep;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class ReplicaDepartmentDirectory implements DepartmentDirectory {

    private final DepartmentViewRepRepository departments;

    @Override
    public Set<String> existingIds(Set<String> departmentIds) {
        return departments.findAllById(departmentIds).stream()
                .filter(department -> !department.isDeleted())
                .map(DepartmentViewRep::getId)
                .collect(Collectors.toSet());
    }
}
