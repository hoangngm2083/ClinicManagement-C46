package com.clinic.c46.organization.staff.application.service;

import com.clinic.c46.organization.contract.enums.Role;
import com.clinic.c46.organization.staff.application.port.in.StaffRoles;
import com.clinic.c46.organization.staff.application.port.out.StaffViewRepository;
import com.clinic.c46.organization.staff.infrastructure.adapter.persistence.jpa.projection.StaffView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class StaffRolesImpl implements StaffRoles {

    private final StaffViewRepository staffViewRepository;

    @Override
    public Optional<Role> roleOf(String staffId) {
        if (staffId == null || staffId.isBlank()) {
            return Optional.empty();
        }
        return staffViewRepository.findById(staffId)
                .filter(staff -> !staff.isDeleted())
                .map(StaffView::getRole);
    }
}
