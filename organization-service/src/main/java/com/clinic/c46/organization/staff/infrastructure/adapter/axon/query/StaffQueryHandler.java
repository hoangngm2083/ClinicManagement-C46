package com.clinic.c46.organization.staff.infrastructure.adapter.axon.query;


import com.clinic.c46.organization.contract.query.ExistsStaffByIdQuery;
import com.clinic.c46.organization.staff.domain.query.GetIdOfAllStaffQuery;
import com.clinic.c46.organization.staff.application.dto.StaffDto;
import com.clinic.c46.organization.staff.application.dto.StaffsPagedDTO;
import com.clinic.c46.organization.staff.application.port.out.StaffViewRepository;
import com.clinic.c46.organization.staff.application.service.StaffViewReader;
import com.clinic.c46.organization.staff.domain.query.FindStaffByIdQuery;
import com.clinic.c46.organization.staff.domain.query.FindStaffScheduleQuery;
import com.clinic.c46.organization.staff.domain.query.GetAllStaffIdOfDepQuery;
import com.clinic.c46.organization.staff.domain.query.GetAllStaffQuery;
import com.clinic.c46.organization.staff.infrastructure.adapter.persistence.jpa.projection.StaffView;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class StaffQueryHandler {

    private final StaffViewRepository staffViewRepository;
    private final StaffViewReader staffViewReader;

    @QueryHandler
    public StaffsPagedDTO handle(GetAllStaffQuery q) {
        return staffViewReader.page(q);
    }

    @QueryHandler
    public Optional<StaffDto> handle(FindStaffByIdQuery query) {
        log.info("Handling FindStaffByIdQuery for staffId: {}", query.staffId());

        return staffViewRepository.findById(query.staffId())
                .map(staffViewReader::toDto);
    }

    @QueryHandler
    public boolean handle(ExistsStaffByIdQuery query) {
        return staffViewRepository.existsById(query.staffId());
    }

    @QueryHandler
    public List<StaffDto> handle(FindStaffScheduleQuery query) {
        log.info("Handling FindStaffScheduleQuery for month: {}, year: {}", query.month(), query.year());

        validateMonthAndYear(query.month(), query.year());

        LocalDate start = LocalDate.of(query.year(), query.month(), 1);
        LocalDate end = start.withDayOfMonth(start.lengthOfMonth());

        return staffViewRepository.findStaffWithDayOffsBetween(start, end).stream()
                .filter(staff -> !staff.isDeleted())
                .map(staffViewReader::toDto)
                .toList();
    }

    @QueryHandler
    public List<String> handle(GetIdOfAllStaffQuery query) {
        return staffViewReader.idsOfAllStaff();
    }

    @QueryHandler
    public List<String> handle(GetAllStaffIdOfDepQuery query) {
        return staffViewRepository.findAllByDepartmentId(query.departmentId())
                .stream()
                .filter(staff -> !staff.isDeleted())
                .map(StaffView::getId)
                .toList();
    }

    private void validateMonthAndYear(int month, int year) {
        try {
            YearMonth.of(year, month);
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid month/year combination: " + month + "/" + year);
        }
    }
}
