package com.clinic.c46.booking.appointment.infrastructure.adapter.rest.controller;

import com.clinic.c46.booking.appointment.application.port.out.SlotViewRepository;
import com.clinic.c46.booking.appointment.domain.command.CreateAppointmentCommand;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.SlotView;
import com.clinic.c46.booking.patient.application.dto.PatientInfo;
import com.clinic.c46.booking.patient.application.port.in.PatientReadService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Dev seeder. Off in production: creating appointments here now also drives booking's own projections and, at the
 * end of a real booking, the confirmation email.
 */
@Profile("!prod")
@RestController
@RequestMapping("/appointment/migration")
@RequiredArgsConstructor
@Slf4j
public class AppointmentMigrationController {

    private final CommandGateway commandGateway;
    private final PatientReadService patientReadService;
    private final SlotViewRepository slotViewRepository;

    @PostMapping("/seed")
    public ResponseEntity<Map<String, Object>> seedAppointments() {
        log.info("Starting appointment seeding process");

        try {
            // Step 1: Get patient IDs
            List<String> patientIds = patientReadService.findAllActive()
                    .stream()
                    .map(PatientInfo::patientId)
                    .toList();
            log.info("Retrieved {} patients", patientIds.size());

            if (patientIds.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("status", "error", "message", "No patients found"));
            }

            // Step 2: Get all available slots
            List<SlotView> availableSlots = slotViewRepository.findAll();
            log.info("Retrieved {} slots from database", availableSlots.size());

            if (availableSlots.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("status", "error", "message", "No slots found in database"));
            }

            // Step 3: Create appointments
            List<String> createdAppointments = new ArrayList<>();
            List<String> failedAppointments = new ArrayList<>();

            for (int i = 0; i < Math.min(availableSlots.size(), patientIds.size()); i++) {
                try {
                    String appointmentId = UUID.randomUUID()
                            .toString();

                    CreateAppointmentCommand command = CreateAppointmentCommand.builder()
                            .appointmentId(appointmentId)
                            .patientId(patientIds.get(i))
                            .slotId(availableSlots.get(i)
                                    .getSlotId())
                            .build();

                    commandGateway.sendAndWait(command);
                    createdAppointments.add(appointmentId);

                } catch (Exception e) {
                    failedAppointments.add(availableSlots.get(i)
                            .getSlotId());
                }

            }


            return ResponseEntity.ok(
                    Map.of("status", "success", "patientsRetrieved", patientIds.size(), "slotsAvailable",
                            availableSlots.size(), "appointmentsCreated", createdAppointments.size(),
                            "appointmentsFailed", failedAppointments.size(), "createdAppointments", createdAppointments,
                            "failedAppointments", failedAppointments));

        } catch (Exception e) {
            log.error("Appointment seeding failed", e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("status", "error", "message", e.getMessage()));
        }
    }

}
