package com.clinic.c46.identity.staff.application.service;

import com.clinic.c46.identity.staff.domain.command.CreateDepartmentCommand;
import com.clinic.c46.identity.staff.domain.command.DeleteDepartmentCommand;

public interface DepartmentService {

    void create(CreateDepartmentCommand cmd);

    void delete(DeleteDepartmentCommand cmd);
}
