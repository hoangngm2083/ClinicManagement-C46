package com.clinic.c46.booking.appointment.application.port.in;

public interface PendingPatients {
    /**
     * @return the patient id for this booking: the one already held or known for this name and phone number,
     *         otherwise (also when clinical cannot be asked) {@code candidateId}, to be confirmed by clinical later
     */
    String resolve(String bookingId, String name, String phone, String candidateId);

    /** The booking failed, or clinical has taken it over. */
    void discard(String bookingId);
}
