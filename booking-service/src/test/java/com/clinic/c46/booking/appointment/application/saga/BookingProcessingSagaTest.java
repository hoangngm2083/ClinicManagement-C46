package com.clinic.c46.booking.appointment.application.saga;

import com.clinic.c46.booking.appointment.application.saga.BookingProcessing.BookingProcessingSaga;
import com.clinic.c46.booking.appointment.domain.command.CreateAppointmentCommand;
import com.clinic.c46.booking.appointment.domain.command.ReleaseFingerprintCommand;
import com.clinic.c46.booking.appointment.domain.command.ReleaseLockedSlotCommand;
import com.clinic.c46.booking.appointment.domain.event.AppointmentCreatedEvent;
import com.clinic.c46.booking.appointment.domain.event.AppointmentCreationFailedEvent;
import com.clinic.c46.booking.appointment.domain.event.BookingRejectedEvent;
import com.clinic.c46.booking.appointment.domain.event.FingerprintReleasedEvent;
import com.clinic.c46.booking.appointment.domain.event.SlotLockedEvent;
import com.clinic.c46.identity.contract.command.VerifyEmailCommand;
import com.clinic.c46.booking.patient.domain.command.CreatePatientCommand;
import com.clinic.c46.booking.patient.domain.command.DeletePatientCommand;
import com.clinic.c46.booking.contract.event.PatientCreationFailedEvent;
import com.clinic.c46.identity.contract.event.EmailVerificationFailedEvent;
import com.clinic.c46.identity.contract.event.EmailVerifiedEvent;
import com.clinic.c46.booking.contract.event.PatientCreatedEvent;
import org.axonframework.eventhandling.PropagatingErrorHandler;
import org.axonframework.test.matchers.Matchers;
import org.axonframework.test.saga.SagaTestFixture;
import org.hamcrest.Matcher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Failure paths of the booking saga.
 *
 * <p>Pins down the split between timeout and command failure: a timeout must ALWAYS roll back
 * (rolling it into the retry branch left the saga with no deadline at all, locking the slot
 * forever), and every retry must re-arm the overall deadline.
 */
class BookingProcessingSagaTest {

    private static final String BOOKING_ID = "booking-1";
    private static final String SLOT_ID = "slot-1";
    private static final String FINGERPRINT = "fp-1";
    private static final String EMAIL = "a@example.com";

    private static final String VERIFICATION_ID = "verification-1";
    private static final String PATIENT_ID = "patient-1";
    private static final String APPOINTMENT_ID = "appointment-1";
    private static final String NOTIFICATION_ID = "notification-1";

    private static final Duration TIMEOUT = Duration.ofMinutes(10);
    private static final Duration PAST_TIMEOUT = Duration.ofMinutes(11);

    private SagaTestFixture<BookingProcessingSaga> fixture;

    @BeforeEach
    void setUp() {
        fixture = new SagaTestFixture<>(BookingProcessingSaga.class);
        fixture.registerListenerInvocationErrorHandler(PropagatingErrorHandler.instance());

        // Deterministic ids: the saga generates them in exactly this order.
        Deque<String> ids = new ArrayDeque<>(
                java.util.List.of(VERIFICATION_ID, PATIENT_ID, APPOINTMENT_ID, NOTIFICATION_ID));
        fixture.registerResource((IdGenerator) () -> ids.isEmpty() ? "extra-id" : ids.poll());

        // Saga publish BookingCompleted/BookingRejected qua EventGateway.
        fixture.registerResource(org.axonframework.eventhandling.gateway.DefaultEventGateway.builder()
                .eventBus(fixture.getEventBus())
                .build());
    }

    private static SlotLockedEvent slotLocked() {
        return SlotLockedEvent.builder()
                .bookingId(BOOKING_ID).slotId(SLOT_ID).fingerprint(FINGERPRINT)
                .name("Nguyen Van A").phone("0900000000").email(EMAIL).build();
    }

    private static EmailVerifiedEvent emailVerified() {
        return EmailVerifiedEvent.builder().verificationId(VERIFICATION_ID).email(EMAIL).build();
    }

    private static PatientCreatedEvent patientCreated() {
        return PatientCreatedEvent.builder()
                .patientId(PATIENT_ID).name("Nguyen Van A").phone("0900000000").email(EMAIL).build();
    }

    private static ReleaseLockedSlotCommand releaseSlot() {
        return ReleaseLockedSlotCommand.builder().slotId(SLOT_ID).fingerprint(FINGERPRINT).build();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Matcher publishedRejection() {
        return Matchers.listWithAnyOf(
                Matchers.messageWithPayload(org.hamcrest.Matchers.instanceOf(BookingRejectedEvent.class)));
    }

    // --- happy path (bao ve khoi regression) ---------------------------------

    @Test
    @DisplayName("Lock slot -> send VerifyEmailCommand and arm the 10 minute overall deadline")
    void startsVerificationAndArmsTheDeadline() {
        fixture.givenNoPriorActivity()
                .whenPublishingA(slotLocked())
                .expectActiveSagas(1)
                .expectDispatchedCommands(VerifyEmailCommand.builder()
                        .verificationId(VERIFICATION_ID).email(EMAIL).build())
                .expectScheduledDeadlineWithName(TIMEOUT, "booking-deadline");
    }

    @Test
    @DisplayName("Email verified -> create the patient")
    void createsPatientAfterVerification() {
        fixture.givenAPublished(slotLocked())
                .whenPublishingA(emailVerified())
                .expectDispatchedCommands(CreatePatientCommand.builder()
                        .patientId(PATIENT_ID).name("Nguyen Van A").phone("0900000000").email(EMAIL).build());
    }

    @Test
    @DisplayName("Patient created -> create the appointment")
    void createsAppointmentAfterPatient() {
        fixture.givenAPublished(slotLocked())
                .andThenAPublished(emailVerified())
                .whenPublishingA(patientCreated())
                .expectDispatchedCommands(CreateAppointmentCommand.builder()
                        .appointmentId(APPOINTMENT_ID).patientId(PATIENT_ID).slotId(SLOT_ID).build());
    }

    @Test
    @DisplayName("Appointment created -> release the fingerprint (confirms the seat is consumed)")
    void releasesFingerprintAfterAppointment() {
        fixture.givenAPublished(slotLocked())
                .andThenAPublished(emailVerified())
                .andThenAPublished(patientCreated())
                .whenPublishingA(AppointmentCreatedEvent.builder()
                        .appointmentId(APPOINTMENT_ID).patientId(PATIENT_ID).slotId(SLOT_ID)
                        .state("CREATED").build())
                .expectDispatchedCommands(ReleaseFingerprintCommand.builder()
                        .slotId(SLOT_ID).fingerprint(FINGERPRINT).build());
    }

    @Test
    @DisplayName("Fingerprint released -> saga ends and the confirmation email is sent")
    void completesAndSendsConfirmationEmail() {
        fixture.givenAPublished(slotLocked())
                .andThenAPublished(emailVerified())
                .andThenAPublished(patientCreated())
                .andThenAPublished(AppointmentCreatedEvent.builder()
                        .appointmentId(APPOINTMENT_ID).patientId(PATIENT_ID).slotId(SLOT_ID)
                        .state("CREATED").build())
                .whenPublishingA(FingerprintReleasedEvent.builder()
                        .slotId(SLOT_ID).fingerprint(FINGERPRINT).build())
                .expectActiveSagas(0)
                .expectDispatchedCommands(
                        com.clinic.c46.platform.contract.command.SendAppointmentInfoCommand.builder()
                                .notificationId(NOTIFICATION_ID).appointmentId(APPOINTMENT_ID).build());
    }

    // --- H8: a timeout must ALWAYS roll back ---------------------------------

    @Test
    @DisplayName("H8: timeout while awaiting email verification releases the seat and rejects the booking")
    void timeoutWhilePendingVerificationRollsBack() {
        fixture.givenAPublished(slotLocked())
                .whenTimeElapses(PAST_TIMEOUT)
                .expectDispatchedCommands(releaseSlot())
                .expectPublishedEventsMatching(publishedRejection())
                .expectActiveSagas(0);
    }

    @Test
    @DisplayName("H8: timeout while awaiting patient creation ROLLS BACK, must not retry")
    void timeoutWhilePendingCreatePatientRollsBack() {
        fixture.givenAPublished(slotLocked())
                .andThenAPublished(emailVerified())
                .whenTimeElapses(PAST_TIMEOUT)
                .expectDispatchedCommands(releaseSlot())
                .expectPublishedEventsMatching(publishedRejection())
                .expectActiveSagas(0);
    }

    @Test
    @DisplayName("H8: timeout after the patient exists must compensate by DELETING that patient")
    void timeoutAfterPatientCreatedCompensatesThePatient() {
        fixture.givenAPublished(slotLocked())
                .andThenAPublished(emailVerified())
                .andThenAPublished(patientCreated())
                .whenTimeElapses(PAST_TIMEOUT)
                .expectDispatchedCommands(
                        releaseSlot(),
                        DeletePatientCommand.builder().patientId(PATIENT_ID).build())
                .expectActiveSagas(0);
    }

    @Test
    @DisplayName("H8: no patient created -> DeletePatientCommand must NOT be sent")
    void doesNotDeleteAPatientThatWasNeverCreated() {
        fixture.givenAPublished(slotLocked())
                .andThenAPublished(emailVerified())
                .whenTimeElapses(PAST_TIMEOUT)
                .expectDispatchedCommands(releaseSlot())
                .expectActiveSagas(0);
    }

    // --- H8: retries must keep the safety net ---------------------------------

    @Test
    @DisplayName("H8: patient creation failure retries AND re-arms the overall deadline")
    void retryKeepsAnOverallDeadlineArmed() {
        fixture.givenAPublished(slotLocked())
                .andThenAPublished(emailVerified())
                .whenPublishingA(PatientCreationFailedEvent.builder().patientId(PATIENT_ID).build())
                .expectActiveSagas(1)
                .expectScheduledDeadlineWithName(TIMEOUT, "booking-deadline");
    }

    @Test
    @DisplayName("H8: timing out while retrying still rolls back (the saga never hangs forever)")
    void timeoutStillFiresWhileRetrying() {
        fixture.givenAPublished(slotLocked())
                .andThenAPublished(emailVerified())
                .andThenAPublished(PatientCreationFailedEvent.builder().patientId(PATIENT_ID).build())
                .whenTimeElapses(PAST_TIMEOUT)
                .expectPublishedEventsMatching(publishedRejection())
                .expectActiveSagas(0);
    }

    @Test
    @DisplayName("H8: appointment creation failure retries and keeps the overall deadline armed")
    void appointmentRetryKeepsDeadlineArmed() {
        fixture.givenAPublished(slotLocked())
                .andThenAPublished(emailVerified())
                .andThenAPublished(patientCreated())
                .whenPublishingA(AppointmentCreationFailedEvent.builder()
                        .appointmentId(APPOINTMENT_ID).reason("db loi").build())
                .expectActiveSagas(1)
                .expectScheduledDeadlineWithName(TIMEOUT, "booking-deadline");
    }

    // --- business errors roll back immediately --------------------------------

    @Test
    @DisplayName("Email verification failure is a BUSINESS error -> roll back immediately, no retry")
    void emailVerificationFailureRollsBackImmediately() {
        fixture.givenAPublished(slotLocked())
                .whenPublishingA(EmailVerificationFailedEvent.builder()
                        .verificationId(VERIFICATION_ID).email(EMAIL).reason("TIMEOUT").build())
                .expectDispatchedCommands(releaseSlot())
                .expectPublishedEventsMatching(publishedRejection())
                .expectActiveSagas(0);
    }
}
