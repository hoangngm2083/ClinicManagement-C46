package com.clinic.c46.platform.notification.application.port.out;

import com.clinic.c46.clinical.contract.dto.ExamDetailsDto;

import java.util.Optional;

/** The examination a result email is about, which clinical owns. Empty means "not yet", same as {@link AppointmentLookup}. */
public interface ExamLookup {

    Optional<ExamDetailsDto> findDetailsById(String examinationId);
}
