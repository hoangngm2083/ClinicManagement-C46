package com.clinic.c46.booking.appointment.infrastructure.adapter.rest.controller;


import com.clinic.c46.booking.appointment.application.dto.AppointmentDto;
import com.clinic.c46.booking.appointment.application.dto.AppointmentSearchCriteria;
import com.clinic.c46.booking.appointment.application.port.in.AppointmentReadService;
import com.clinic.c46.booking.appointment.application.port.in.BookingService;
import com.clinic.c46.booking.appointment.domain.command.UpdateAppointmentStateCommand;
import com.clinic.c46.booking.appointment.domain.enums.AppointmentState;
import com.clinic.c46.booking.appointment.infrastructure.adapter.rest.dto.CreateAppointmentRequest;
import com.clinic.c46.platform.starter.web.BasePagedResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/appointments")
@RequiredArgsConstructor
@Validated
public class AppointmentController {

    private final BookingService bookingService;
    private final AppointmentReadService appointmentReadService;

    @GetMapping
    public BasePagedResponse<AppointmentDto> getAllAppointments(
            @RequestParam(defaultValue = "0") Integer page, @RequestParam(defaultValue = "0") Integer size,
            @RequestParam(defaultValue = "createdAt") String sortBy, @RequestParam(defaultValue = "ASC") String sort,
            @RequestParam(required = false) String keyword, @RequestParam(required = false) String state,
            @RequestParam(required = false) LocalDate dateFrom, @RequestParam(required = false) LocalDate dateTo) {

        return appointmentReadService.search(new AppointmentSearchCriteria(page, size, sortBy, sort, keyword, state,
                dateFrom, dateTo));
    }

    @PostMapping
    public CompletableFuture<ResponseEntity<Map<String, String>>> createAppointment(
            @RequestBody CreateAppointmentRequest request) {

        return bookingService.createAppointment(request.getPatientId(), request.getSlotId())
                .thenApply(appointmentId -> ResponseEntity.created(URI.create("/appointments/" + appointmentId))
                        .body(Map.of("appointmentId", appointmentId)));
    }

    @PatchMapping("/{appointmentId}")
    public CompletableFuture<ResponseEntity<Map<String, String>>> updateAppointmentState(
            @PathVariable String appointmentId, @Valid @RequestBody AppointmentState state) {

        UpdateAppointmentStateCommand cmd = UpdateAppointmentStateCommand.builder()
                .appointmentId(appointmentId)
                .newState(state.name())
                .build();

        return bookingService.updateAppointmentState(cmd)
                .thenApply(r -> ResponseEntity.accepted()
                        .body(Map.of("appointmentId", appointmentId, "newState", cmd.newState())));
    }

    @GetMapping("/{appointmentId}")
    public ResponseEntity<?> getAppointment(@PathVariable String appointmentId) {
        return appointmentReadService.findById(appointmentId)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }


    @DeleteMapping("/{appointmentId}")
    public ResponseEntity<Void> deleteAppointment(@PathVariable String appointmentId) {
        bookingService.deleteAppointment(appointmentId);
        return ResponseEntity.noContent()
                .build();
    }

}
