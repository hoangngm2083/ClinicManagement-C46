package com.clinic.c46.organization.staff.application.port.in;

import com.clinic.c46.organization.staff.domain.command.CreateDepartmentCommand;
import com.clinic.c46.organization.staff.domain.command.DeleteDepartmentCommand;

public interface DepartmentService {

    void create(CreateDepartmentCommand cmd);

    void delete(DeleteDepartmentCommand cmd);
}
