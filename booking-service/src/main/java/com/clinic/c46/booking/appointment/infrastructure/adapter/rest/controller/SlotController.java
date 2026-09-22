package com.clinic.c46.booking.appointment.infrastructure.adapter.rest.controller;

import com.clinic.c46.booking.appointment.application.dto.CreateSlotInput;
import com.clinic.c46.booking.appointment.application.dto.SlotDto;
import com.clinic.c46.booking.appointment.application.port.in.SlotReadService;
import com.clinic.c46.booking.appointment.application.port.in.SlotService;
import com.clinic.c46.booking.appointment.infrastructure.adapter.rest.dto.CreateSlotRequest;
import com.clinic.c46.booking.appointment.infrastructure.adapter.rest.dto.UpdateSlotMaxQuantityRequest;
import com.clinic.c46.platform.starter.web.BasePagedResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.CompletableFuture;


@RestController
@RequiredArgsConstructor
@RequestMapping("/slot")
@Slf4j
public class SlotController {
    private final SlotReadService slotReadService;
    private final SlotService slotService;


    @PostMapping
    public CompletableFuture<ResponseEntity<Map<String, String>>> createSlot(@RequestBody CreateSlotRequest createSlotRequest) {
        CreateSlotInput input = new CreateSlotInput(createSlotRequest.getShift(), createSlotRequest.getDate(),
                createSlotRequest.getMedicalPackageId(), createSlotRequest.getMaxQuantity());
        return slotService.create(input)
                .thenApply(slotId -> ResponseEntity.created(URI.create("/booking/slot/" + slotId))
                        .body(Map.of("slotId", slotId)));
    }

    @GetMapping
    public ResponseEntity<BasePagedResponse<SlotDto>> getAllSlots(
            @RequestParam("medicalPackageId") String medicalPackageId,
            @RequestParam(value = "dateFrom", required = false) LocalDate dateFrom,
            @RequestParam(value = "dateTo", required = false) LocalDate dateTo) {
        return ResponseEntity.ok(slotReadService.findByPackage(medicalPackageId, dateFrom, dateTo));
    }

    @PatchMapping("/{slotId}")
    public CompletableFuture<ResponseEntity<Void>> updateSlotMaxQuantity(@PathVariable("slotId") String slotId,
            @RequestBody UpdateSlotMaxQuantityRequest request) {
        return slotService.update(slotId, request.getMaxQuantity())
                .thenApply(v -> ResponseEntity.ok().build());
    }
}
