package com.clinic.c46.organization.staff.infrastructure.adapter.rest.controller;


import com.clinic.c46.platform.starter.helper.SortDirection;
import com.clinic.c46.organization.staff.application.dto.CreateStaffInput;
import com.clinic.c46.organization.staff.application.dto.StaffDto;
import com.clinic.c46.organization.staff.application.dto.StaffsPagedDTO;
import com.clinic.c46.organization.staff.application.dto.UpdateStaffInput;
import com.clinic.c46.organization.staff.domain.valueObject.DayOff;
import com.clinic.c46.organization.staff.infrastructure.adapter.rest.dto.CreateStaffRequest;
import com.clinic.c46.organization.staff.infrastructure.adapter.rest.dto.RequestDayOffsRequest;
import com.clinic.c46.organization.staff.infrastructure.adapter.rest.dto.UpdateStaffRequest;
import com.clinic.c46.organization.staff.application.port.in.StaffService;
import com.clinic.c46.organization.staff.domain.query.FindStaffByIdQuery;
import com.clinic.c46.organization.staff.domain.query.FindStaffScheduleQuery;
import com.clinic.c46.organization.staff.domain.query.GetAllStaffQuery;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/staff")
@RequiredArgsConstructor
@Validated
public class StaffController {

    private final StaffService staffService;
    private final QueryGateway queryGateway;


    @PostMapping
    public CompletableFuture<ResponseEntity<String>> createStaff(@Valid @RequestBody CreateStaffRequest request) {
        return staffService.createStaff(new CreateStaffInput(request.name(), request.email(), request.phone(),
                        request.description(), request.image(), request.role(), request.eSignature(),
                        request.departmentId(), request.password()))
                .thenApply(staffId -> ResponseEntity.status(HttpStatus.CREATED)
                        .body(staffId));
    }

    @PutMapping("/{staffId}")
    public CompletableFuture<ResponseEntity<Void>> updateStaff(@PathVariable String staffId,
            @Valid @RequestBody UpdateStaffRequest request) {
        return staffService.updateStaff(staffId, new UpdateStaffInput(request.name(), request.phone(),
                        request.description(), request.image(), request.role(), request.eSignature(),
                        request.departmentId()))
                .thenApply(ResponseEntity::ok);

    }

    @PostMapping("/{staffId}/day-off")
    public CompletableFuture<ResponseEntity<Void>> requestDayOff(@PathVariable String staffId,
            @Valid @RequestBody RequestDayOffsRequest request) {
        return staffService.requestDayOff(staffId, request.dayOffs().stream()
                        .map(dayOff -> new DayOff(dayOff.date(), dayOff.shift(), dayOff.reason()))
                        .collect(Collectors.toSet()))
                .thenApply(ResponseEntity::ok);
    }

    @DeleteMapping("/{staffId}")
    public CompletableFuture<ResponseEntity<Void>> deleteStaff(@PathVariable String staffId) {
        return staffService.deleteStaff(staffId)
                .thenApply(ResponseEntity::ok);
    }

    @GetMapping
    public CompletableFuture<ResponseEntity<StaffsPagedDTO>> getAllStaffs(
            @RequestParam(required = false) String keyword, @RequestParam(required = false) Integer role,
            @RequestParam(required = false) String departmentId, @RequestParam(required = false) String sortBy,
            @RequestParam(required = false, defaultValue = "ASC") String sort,
            @RequestParam(required = false, defaultValue = "1") @Min(value = 1, message = "Page must be at least 1") Integer page,
            @RequestParam(required = false, defaultValue = "0") @Min(value = 0, message = "Size must be non-negative") Integer size) {
        GetAllStaffQuery query = GetAllStaffQuery.builder()
                .keyword(keyword)
                .role(role)
                .departmentId(departmentId)
                .sortBy(sortBy)
                .sort(SortDirection.valueOf(sort))
                .page(page)
                .size(size)
                .build();

        return queryGateway.query(query, ResponseTypes.instanceOf(StaffsPagedDTO.class))
                .thenApply(ResponseEntity::ok);
    }


    @GetMapping("/{staffId}")
    public CompletableFuture<ResponseEntity<StaffDto>> getStaffById(@PathVariable String staffId) {
        return queryGateway.query(new FindStaffByIdQuery(staffId), ResponseTypes.instanceOf(StaffDto.class))
                .thenApply(ResponseEntity::ok);
    }

    @GetMapping("/schedule")
    public CompletableFuture<ResponseEntity<List<StaffDto>>> getStaffSchedule(
            @RequestParam @NotNull(message = "Month is required") @Min(value = 1, message = "Month must be at least 1") @Max(value = 12, message = "Month must be at most 12") int month,

            @RequestParam @NotNull(message = "Year is required") @Min(value = 2000, message = "Year must be from 2000") @Max(value = 2100, message = "Year must be up to 2100") int year) {

        FindStaffScheduleQuery query = new FindStaffScheduleQuery(month, year);

        return queryGateway.query(query, ResponseTypes.multipleInstancesOf(StaffDto.class))
                .thenApply(ResponseEntity::ok);
    }
}
