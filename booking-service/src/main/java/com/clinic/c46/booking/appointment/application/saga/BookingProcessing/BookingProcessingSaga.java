package com.clinic.c46.booking.appointment.application.saga.BookingProcessing;


import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.booking.appointment.application.saga.IdGenerator;
import com.clinic.c46.booking.appointment.domain.command.CreateAppointmentCommand;
import com.clinic.c46.booking.appointment.domain.command.ReleaseFingerprintCommand;
import com.clinic.c46.booking.appointment.domain.command.ReleaseLockedSlotCommand;
import com.clinic.c46.booking.appointment.domain.event.*;
import com.clinic.c46.identity.contract.command.VerifyEmailCommand;
import com.clinic.c46.platform.contract.command.SendAppointmentInfoCommand;
import com.clinic.c46.booking.patient.domain.command.CreatePatientCommand;
import com.clinic.c46.booking.patient.domain.command.DeletePatientCommand;
import com.clinic.c46.booking.contract.event.PatientCreationFailedEvent;
import com.clinic.c46.identity.contract.event.EmailVerificationFailedEvent;
import com.clinic.c46.identity.contract.event.EmailVerifiedEvent;
import com.clinic.c46.booking.contract.event.PatientCreatedEvent;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.deadline.DeadlineManager;
import org.axonframework.deadline.annotation.DeadlineHandler;
import org.axonframework.eventhandling.gateway.EventGateway;
import org.axonframework.modelling.saga.EndSaga;
import org.axonframework.modelling.saga.SagaEventHandler;
import org.axonframework.modelling.saga.SagaLifecycle;
import org.axonframework.modelling.saga.StartSaga;
import org.axonframework.spring.stereotype.Saga;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;

/**
 * Booking flow: lock slot -> verify email -> create patient -> create appointment.
 *
 * <p>Two distinct failure paths: {@link #onBookingDeadline(String)} (timeout) ALWAYS rolls back,
 * only {@link #onStepFailed} may retry. Every retry must {@link #rearmOverallDeadline()},
 * otherwise the saga loses its timeout and the slot stays locked forever.
 */
@Saga
@Slf4j
@NoArgsConstructor
@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
@ProcessingGroup("BookingProcessingSagaProcessor")
public class BookingProcessingSaga {
    private static final String DEADLINE_NAME = "booking-deadline";
    private static final int MAX_RETRY = 3;
    private static final String RETRY_CREATE_PATIENT = "retry-create-patient";
    private static final String RETRY_CREATE_APPOINTMENT = "retry-create-appointment";
    private static final Duration BOOKING_TIMEOUT = Duration.ofMinutes(10);
    private static final long SCHEDULE_RETRY_MILLIS = 500L;

    @Autowired
    @JsonIgnore
    private transient CommandGateway commandGateway;
    @Autowired
    @JsonIgnore
    private transient EventGateway eventGateway;
    @Autowired
    @JsonIgnore
    private transient DeadlineManager deadlineManager;
    @Autowired
    @JsonIgnore
    private transient IdGenerator idGenerator;

    private int retryCountPatient = 0;
    private int retryCountAppointment = 0;

    private BookingProcessingStateMachine stateMachine;

    private String reason;
    private String deadlineId;
    private String fingerprint;
    private String slotId;
    private String bookingId;
    private String name;
    private String phone;
    private String email;
    private String patientId;
    private String appointmentId;
    private String verificationId;
    /** Whether the patient was actually created - decides if compensation is needed. */
    private boolean patientCreated = false;

    @StartSaga
    @SagaEventHandler(associationProperty = "bookingId")
    public void handle(SlotLockedEvent event) {
        log.info("SlotLockedEvent in Saga for bookingId Id : {}", event.bookingId());
        this.stateMachine = BookingProcessingStateMachine.LOCKED;
        this.bookingId = event.bookingId();
        this.name = event.name();
        this.phone = event.phone();
        this.email = event.email();
        this.fingerprint = event.fingerprint();
        this.slotId = event.slotId();

        rearmOverallDeadline();

        this.verificationId = idGenerator.newId();

        SagaLifecycle.associateWith("verificationId", this.verificationId);
        this.commandGateway.send(VerifyEmailCommand.builder()
                .verificationId(this.verificationId)
                .email(this.email)
                .build());

        this.stateMachine = BookingProcessingStateMachine.PENDING_VERIFY_PATIENT_EMAIL;
    }

    @SagaEventHandler(associationProperty = "verificationId")
    public void handle(EmailVerificationFailedEvent event) {
        // Email verification failure is a BUSINESS error - retrying will not help.
        onStepFailed(EmailVerificationFailedEvent.class.getSimpleName().replace("Event", ""), false);
    }

    @SagaEventHandler(associationProperty = "verificationId")
    public void handle(EmailVerifiedEvent event) {
        this.patientId = idGenerator.newId();
        SagaLifecycle.associateWith("patientId", this.patientId);
        commandGateway.send(CreatePatientCommand.builder()
                .patientId(this.patientId)
                .phone(this.phone)
                .email(this.email)
                .name(this.name)
                .build());
        this.stateMachine = BookingProcessingStateMachine.PENDING_CREATE_PATIENT;
    }

    @SagaEventHandler(associationProperty = "patientId")
    public void on(PatientCreationFailedEvent event) {
        onStepFailed(PatientCreationFailedEvent.class.getSimpleName().replace("Event", ""), true);
    }

    @SagaEventHandler(associationProperty = "patientId")
    public void on(PatientCreatedEvent event) {
        this.patientCreated = true;
        this.appointmentId = idGenerator.newId();

        SagaLifecycle.associateWith("appointmentId", this.appointmentId);

        this.commandGateway.send(CreateAppointmentCommand.builder()
                .appointmentId(this.appointmentId)
                .patientId(this.patientId)
                .slotId(this.slotId)
                .build());

        this.stateMachine = BookingProcessingStateMachine.PENDING_CREATE_APPOINTMENT;
    }

    @SagaEventHandler(associationProperty = "appointmentId")
    public void on(AppointmentCreationFailedEvent event) {
        onStepFailed(AppointmentCreationFailedEvent.class.getSimpleName().replace("Event", ""), true);
    }

    @SagaEventHandler(associationProperty = "appointmentId")
    public void handle(AppointmentCreatedEvent event) {
        this.stateMachine = BookingProcessingStateMachine.PENDING_RELEASE_SLOT_LOCKED;
        SagaLifecycle.associateWith("fingerprint", this.fingerprint);

        this.commandGateway.send(ReleaseFingerprintCommand.builder()
                        .slotId(this.slotId)
                        .fingerprint(this.fingerprint)
                        .build())
                .exceptionally(ex -> {
                    log.error("Failed to release fingerprint for appointmentId: {}", this.appointmentId, ex);
                    return null;
                });
    }

    /**
     * Booking completed.
     *
     * <p>KNOWN ISSUE: associating on {@code fingerprint} is wrong - one fingerprint can hold seats
     * in several slots the same day, so two sagas share {@code fingerprint=X} and slot A's
     * {@code FingerprintReleasedEvent} also ends slot B's saga. Proper fix is to carry
     * {@code bookingId} on the command/event and associate on that, which changes the event schema
     * and needs {@code @Revision} + an upcaster.
     */
    @EndSaga
    @SagaEventHandler(associationProperty = "fingerprint")
    public void on(FingerprintReleasedEvent event) {
        this.cancelDeadline();
        this.eventGateway.publish(BookingCompletedEvent.builder()
                .bookingId(this.bookingId)
                .appointmentId(this.appointmentId)
                .patientId(this.patientId)
                .build());
        this.stateMachine = BookingProcessingStateMachine.COMPLETED;

        // Sent after the booking completes; NotificationService retries if the read model lags.
        this.commandGateway.send(SendAppointmentInfoCommand.builder()
                        .notificationId(idGenerator.newId())
                        .appointmentId(this.appointmentId)
                        .build())
                .exceptionally(ex -> {
                    log.error("Failed to send appointment notification email for appointmentId: {}",
                            this.appointmentId, ex);
                    return null;
                });
    }

    /**
     * Overall timeout: ALWAYS rolls back, whatever the current state.
     */
    @DeadlineHandler(deadlineName = DEADLINE_NAME)
    public void onBookingDeadline(String bookingId) {
        log.warn("[BookingProcessingSaga] Het gio cho bookingId {} o trang thai {}",
                bookingId, this.stateMachine);
        this.reason = BookingProcessingStateMachine.TIMEOUT.name();
        this.stateMachine = BookingProcessingStateMachine.TIMEOUT;
        rollbackWithCompensation();
    }

    /**
     * A saga step failed.
     *
     * @param reason    reported back to the person who booked
     * @param retryable true for infrastructure errors, false for business errors
     */
    private void onStepFailed(String reason, boolean retryable) {
        this.reason = reason;

        if (!retryable) {
            cancelDeadline();
            rollbackWithCompensation();
            return;
        }

        if (this.stateMachine == BookingProcessingStateMachine.PENDING_CREATE_PATIENT) {
            retryCreatePatient();
            return;
        }
        if (this.stateMachine == BookingProcessingStateMachine.PENDING_CREATE_APPOINTMENT) {
            retryCreateAppointment();
            return;
        }

        cancelDeadline();
        rollbackWithCompensation();
    }

    private void rollbackWithCompensation() {
        log.warn("[rollbackWithCompensation] for [bookingId]: {}", this.bookingId);

        // 1. Give the held seat back
        this.commandGateway.send(ReleaseLockedSlotCommand.builder()
                .slotId(this.slotId)
                .fingerprint(this.fingerprint)
                .build());

        // 2. Delete the patient only if one was actually created
        if (this.patientCreated && this.patientId != null) {
            commandGateway.send(DeletePatientCommand.builder()
                    .patientId(this.patientId)
                    .build());
        }

        log.error("[Publish Booking Rejected] for [bookingId]: {}, [state]: {}", this.bookingId, this.stateMachine);
        // 3. Tell the booker and end the saga
        eventGateway.publish(BookingRejectedEvent.builder()
                .bookingId(this.bookingId)
                .reason(this.reason)
                .build());
        SagaLifecycle.end();
    }

    private void retryCreatePatient() {
        if (this.retryCountPatient >= MAX_RETRY) {
            log.error("Max retry exceeded for patient creation. Rollback.");
            cancelDeadline();
            rollbackWithCompensation();
            return;
        }
        this.retryCountPatient++;
        // Re-arm the overall deadline: a retrying saga must never lose its safety net.
        rearmOverallDeadline();
        deadlineManager.schedule(backoff(this.retryCountPatient), RETRY_CREATE_PATIENT, this.patientId);
    }

    @DeadlineHandler(deadlineName = RETRY_CREATE_PATIENT)
    public void onRetryCreatePatient(String patientId) {
        commandGateway.send(CreatePatientCommand.builder()
                .patientId(this.patientId)
                .email(this.email)
                .name(this.name)
                .phone(this.phone)
                .build());
    }

    private void retryCreateAppointment() {
        if (this.retryCountAppointment >= MAX_RETRY) {
            log.error("[Max retry exceeded] for [appointment creation] => [Rollback].");
            cancelDeadline();
            rollbackWithCompensation();
            return;
        }
        this.retryCountAppointment++;
        rearmOverallDeadline();
        deadlineManager.schedule(backoff(this.retryCountAppointment), RETRY_CREATE_APPOINTMENT, this.appointmentId);
    }

    @DeadlineHandler(deadlineName = RETRY_CREATE_APPOINTMENT)
    public void onRetryCreateAppointment(String appointmentId) {
        this.commandGateway.send(CreateAppointmentCommand.builder()
                .patientId(this.patientId)
                .appointmentId(this.appointmentId)
                .slotId(this.slotId)
                .build());
    }

    private static Duration backoff(int attempt) {
        return Duration.ofMillis(SCHEDULE_RETRY_MILLIS * attempt);
    }

    /** Cancels the previous overall deadline (if any) and schedules a fresh one. */
    private void rearmOverallDeadline() {
        cancelDeadline();
        this.deadlineId = deadlineManager.schedule(BOOKING_TIMEOUT, DEADLINE_NAME, this.bookingId);
    }

    private void cancelDeadline() {
        if (deadlineId != null) {
            deadlineManager.cancelSchedule(DEADLINE_NAME, deadlineId);
            log.info("Deadline cancelled for bookingId: {}", bookingId);
            deadlineId = null;
        }
    }
}
